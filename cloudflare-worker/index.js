const PROJECT_ID = "love-two-chat";
const FIREBASE_AUTH_URL =
  "https://identitytoolkit.googleapis.com/v1/accounts:lookup";

const FIRESTORE_URL =
  `https://firestore.googleapis.com/v1/projects/${PROJECT_ID}/databases/(default)/documents`;

const FCM_URL =
  `https://fcm.googleapis.com/v1/projects/${PROJECT_ID}/messages:send`;

let cachedAccessToken = null;
let cachedTokenExpiry = 0;

function json(data, status = 200) {
  return new Response(JSON.stringify(data), {
    status,
    headers: {
      "Content-Type": "application/json; charset=utf-8",
      "Cache-Control": "no-store"
    }
  });
}

function decodeField(value) {
  if (!value) return null;
  if ("stringValue" in value) return value.stringValue;
  if ("integerValue" in value) return Number(value.integerValue);
  if ("booleanValue" in value) return value.booleanValue;
  if ("timestampValue" in value) return value.timestampValue;
  if ("arrayValue" in value) {
    return (value.arrayValue.values || []).map(decodeField);
  }
  if ("mapValue" in value) {
    return decodeFields(value.mapValue.fields || {});
  }
  return null;
}

function decodeFields(fields) {
  const result = {};
  for (const [key, value] of Object.entries(fields || {})) {
    result[key] = decodeField(value);
  }
  return result;
}

function encodeBase64Url(bytes) {
  let binary = "";
  for (const byte of bytes) binary += String.fromCharCode(byte);

  return btoa(binary)
    .replace(/\+/g, "-")
    .replace(/\//g, "_")
    .replace(/=+$/g, "");
}

function encodeTextBase64Url(value) {
  return encodeBase64Url(new TextEncoder().encode(value));
}

function pemToBytes(pem) {
  const clean = pem
    .replace(/-----BEGIN PRIVATE KEY-----/g, "")
    .replace(/-----END PRIVATE KEY-----/g, "")
    .replace(/\s/g, "");

  const binary = atob(clean);
  const bytes = new Uint8Array(binary.length);

  for (let i = 0; i < binary.length; i++) {
    bytes[i] = binary.charCodeAt(i);
  }

  return bytes;
}

async function getGoogleAccessToken(env) {
  if (cachedAccessToken && Date.now() < cachedTokenExpiry) {
    return cachedAccessToken;
  }

  const serviceAccount = JSON.parse(env.FIREBASE_SERVICE_ACCOUNT_JSON);

  if (
    serviceAccount.project_id !== PROJECT_ID ||
    !serviceAccount.client_email ||
    !serviceAccount.private_key
  ) {
    throw new Error("Invalid Firebase service account");
  }

  const now = Math.floor(Date.now() / 1000);

  const header = encodeTextBase64Url(
    JSON.stringify({ alg: "RS256", typ: "JWT" })
  );

  const claims = encodeTextBase64Url(JSON.stringify({
    iss: serviceAccount.client_email,
    scope:
      "https://www.googleapis.com/auth/datastore " +
      "https://www.googleapis.com/auth/firebase.messaging",
    aud: serviceAccount.token_uri ||
      "https://oauth2.googleapis.com/token",
    iat: now,
    exp: now + 3600
  }));

  const unsigned = `${header}.${claims}`;

  const privateKey = await crypto.subtle.importKey(
    "pkcs8",
    pemToBytes(serviceAccount.private_key),
    {
      name: "RSASSA-PKCS1-v1_5",
      hash: "SHA-256"
    },
    false,
    ["sign"]
  );

  const signature = await crypto.subtle.sign(
    "RSASSA-PKCS1-v1_5",
    privateKey,
    new TextEncoder().encode(unsigned)
  );

  const assertion = `${unsigned}.${encodeBase64Url(
    new Uint8Array(signature)
  )}`;

  const response = await fetch(
    serviceAccount.token_uri || "https://oauth2.googleapis.com/token",
    {
      method: "POST",
      headers: {
        "Content-Type": "application/x-www-form-urlencoded"
      },
      body: new URLSearchParams({
        grant_type: "urn:ietf:params:oauth:grant-type:jwt-bearer",
        assertion
      })
    }
  );

  const data = await response.json();

  if (!response.ok || !data.access_token) {
    throw new Error("Google authentication failed");
  }

  cachedAccessToken = data.access_token;
  cachedTokenExpiry = Date.now() +
    Math.max(60, (data.expires_in || 3600) - 120) * 1000;

  return cachedAccessToken;
}

async function firestoreGet(path, accessToken) {
  const response = await fetch(
    `${FIRESTORE_URL}/${path}`,
    {
      headers: {
        Authorization: `Bearer ${accessToken}`
      }
    }
  );

  if (response.status === 404) return null;

  if (!response.ok) {
    throw new Error("Firestore read failed");
  }

  return response.json();
}

async function verifyFirebaseUser(idToken, env) {
  const response = await fetch(
    `${FIREBASE_AUTH_URL}?key=${encodeURIComponent(env.FIREBASE_WEB_API_KEY)}`,
    {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ idToken })
    }
  );

  const data = await response.json();
  const user = data.users?.[0];

  if (!response.ok || !user || user.emailVerified !== true) {
    return null;
  }

  return user;
}

async function listPartnerTokens(partnerUid, accessToken) {
  const path =
    `users/${encodeURIComponent(partnerUid)}/fcmTokens`;

  const response = await fetch(
    `${FIRESTORE_URL}/${path}?pageSize=100`,
    {
      headers: {
        Authorization: `Bearer ${accessToken}`
      }
    }
  );

  if (!response.ok) {
    throw new Error("FCM token lookup failed");
  }

  const data = await response.json();

  return (data.documents || [])
    .map(doc => decodeFields(doc.fields || {}).token)
    .filter(token => typeof token === "string" && token.length > 20);
}

async function claimNotification(eventId, accessToken) {
  const url =
    `${FIRESTORE_URL}/notificationEvents?documentId=${eventId}`;

  const response = await fetch(url, {
    method: "POST",
    headers: {
      Authorization: `Bearer ${accessToken}`,
      "Content-Type": "application/json"
    },
    body: JSON.stringify({
      fields: {
        status: { stringValue: "processing" },
        createdAt: {
          timestampValue: new Date().toISOString()
        }
      }
    })
  });

  if (response.status === 409) return false;

  if (!response.ok) {
    throw new Error("Notification lock failed");
  }

  return true;
}

async function deleteNotificationClaim(eventId, accessToken) {
  await fetch(
    `${FIRESTORE_URL}/notificationEvents/${eventId}`,
    {
      method: "DELETE",
      headers: {
        Authorization: `Bearer ${accessToken}`
      }
    }
  );
}

async function markNotificationSent(eventId, accessToken) {
  await fetch(
    `${FIRESTORE_URL}/notificationEvents/${eventId}?updateMask.fieldPaths=status`,
    {
      method: "PATCH",
      headers: {
        Authorization: `Bearer ${accessToken}`,
        "Content-Type": "application/json"
      },
      body: JSON.stringify({
        fields: {
          status: { stringValue: "sent" }
        }
      })
    }
  );
}

async function sendFcm(token, title, body, accessToken, pairId, messageId) {
  const response = await fetch(FCM_URL, {
    method: "POST",
    headers: {
      Authorization: `Bearer ${accessToken}`,
      "Content-Type": "application/json"
    },
    body: JSON.stringify({
      message: {
        token,
        data: {
          title: String(title).slice(0, 100),
          body: String(body).slice(0, 4000),
          pairId: String(pairId),
          messageId: String(messageId)
        },
        android: {
          priority: "HIGH",
          ttl: "86400s"
        }
      }
    })
  });

  return response.ok;
}

async function handleRequest(request, env) {
  if (request.method !== "POST") {
    return json({ error: "Method not allowed" }, 405);
  }

  const authorization = request.headers.get("Authorization") || "";
  const match = authorization.match(/^Bearer\s+(.+)$/i);

  if (!match) {
    return json({ error: "Unauthorized" }, 401);
  }

  let input;

  try {
    input = await request.json();
  } catch {
    return json({ error: "Invalid request" }, 400);
  }

  const pairId = input.pairId;
  const messageId = input.messageId;

  if (
    typeof pairId !== "string" ||
    typeof messageId !== "string" ||
    !/^[A-Za-z0-9_-]{1,150}$/.test(pairId) ||
    !/^[A-Za-z0-9_-]{1,150}$/.test(messageId)
  ) {
    return json({ error: "Invalid request" }, 400);
  }

  const firebaseUser = await verifyFirebaseUser(match[1], env);

  if (!firebaseUser) {
    return json({ error: "Unauthorized" }, 401);
  }

  const uid = firebaseUser.localId;
  const accessToken = await getGoogleAccessToken(env);

  const [pairDoc, senderDoc, messageDoc] = await Promise.all([
    firestoreGet(`pairs/${encodeURIComponent(pairId)}`, accessToken),
    firestoreGet(`users/${encodeURIComponent(uid)}`, accessToken),
    firestoreGet(
      `pairs/${encodeURIComponent(pairId)}/messages/${encodeURIComponent(messageId)}`,
      accessToken
    )
  ]);

  if (!pairDoc || !senderDoc || !messageDoc) {
    return json({ error: "Not found" }, 404);
  }

  const pair = decodeFields(pairDoc.fields);
  const sender = decodeFields(senderDoc.fields);
  const message = decodeFields(messageDoc.fields);

  const members = pair.members;

  if (
    pair.status !== "active" ||
    !Array.isArray(members) ||
    members.length !== 2 ||
    new Set(members).size !== 2 ||
    !members.includes(uid) ||
    sender.pairId !== pairId ||
    message.senderId !== uid ||
    typeof message.text !== "string" ||
    !message.text.trim() ||
    !message.createdAt
  ) {
    return json({ error: "Not allowed" }, 403);
  }

  const partnerUid = members.find(member => member !== uid);

  if (!partnerUid) {
    return json({ error: "Not allowed" }, 403);
  }

  const partnerDoc = await firestoreGet(
    `users/${encodeURIComponent(partnerUid)}`,
    accessToken
  );

  if (!partnerDoc) {
    return json({ error: "Partner not found" }, 404);
  }

  const partner = decodeFields(partnerDoc.fields);

  if (partner.pairId !== pairId) {
    return json({ error: "Pair mismatch" }, 403);
  }

  const tokens = await listPartnerTokens(partnerUid, accessToken);

  if (tokens.length === 0) {
    return json({ success: true, sent: 0 });
  }

  const eventBytes = await crypto.subtle.digest(
    "SHA-256",
    new TextEncoder().encode(`${pairId}:${messageId}`)
  );

  const eventId = encodeBase64Url(new Uint8Array(eventBytes));

  const claimed = await claimNotification(eventId, accessToken);

  if (!claimed) {
    return json({ success: true, duplicate: true });
  }

  const senderName =
    typeof sender.displayName === "string" && sender.displayName.trim()
      ? sender.displayName.trim()
      : "رسالة جديدة";

  const results = await Promise.all(
    tokens.map(token =>
      sendFcm(token, senderName, message.text, accessToken, pairId, messageId)
        .catch(() => false)
    )
  );

  const sent = results.filter(Boolean).length;

  if (sent === 0) {
    await deleteNotificationClaim(eventId, accessToken);
    return json({ error: "Notification delivery failed" }, 502);
  }

  await markNotificationSent(eventId, accessToken);

  return json({ success: true, sent });
}

export default {
  async fetch(request, env) {
    try {
      return await handleRequest(request, env);
    } catch {
      return json({ error: "Internal server error" }, 500);
    }
  }
};
