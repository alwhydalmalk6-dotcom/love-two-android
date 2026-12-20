import { readFileSync } from 'node:fs';
import {
  initializeTestEnvironment,
  assertSucceeds,
  assertFails
} from '@firebase/rules-unit-testing';
import test, { before, after } from 'node:test';
import {
  doc,
  setDoc,
  writeBatch,
  serverTimestamp,
  Timestamp
} from 'firebase/firestore';

const env = await initializeTestEnvironment({
  projectId: 'love-two-chat',
  firestore: {
    host: '127.0.0.1',
    port: 8080,
    rules: readFileSync('firestore.rules', 'utf8')
  }
});

before(async () => {
  await env.withSecurityRulesDisabled(async context => {
    const db = context.firestore();
    const now = Timestamp.now();
    const expiry = Timestamp.fromMillis(Date.now() + 86400000);

    for (const [uid, phone] of [
      ['alice', '+967712345678'],
      ['bob', '+967712345679'],
      ['charlie', '+967712345680']
    ]) {
      await setDoc(doc(db, 'users', uid), {
        displayName: uid,
        phoneNumber: phone,
        createdAt: now,
        updatedAt: now
      });
    }

    await setDoc(doc(db, 'invites', 'invite-bob'), {
      createdBy: 'alice',
      recipientEmail: 'bob@example.com',
      recipientPhone: '+967712345679',
      status: 'pending',
      createdAt: now,
      expiresAt: expiry
    });

    await setDoc(doc(db, 'invites', 'invite-charlie'), {
      createdBy: 'alice',
      recipientEmail: 'bob@example.com',
      recipientPhone: '+967712345679',
      status: 'pending',
      createdAt: now,
      expiresAt: expiry
    });
  });
});

test('verified intended email can accept invite and create pair', async () => {
  const db = env.authenticatedContext('bob', {
    email: 'bob@example.com',
    email_verified: true
  }).firestore();

  const batch = writeBatch(db);

  batch.set(doc(db, 'pairs', 'pair-bob'), {
    members: ['alice', 'bob'],
    status: 'active',
    inviteId: 'invite-bob',
    createdAt: serverTimestamp()
  });

  batch.update(doc(db, 'users', 'alice'), { pairId: 'pair-bob' });
  batch.update(doc(db, 'users', 'bob'), { pairId: 'pair-bob' });

  batch.update(doc(db, 'invites', 'invite-bob'), {
    status: 'accepted',
    acceptedBy: 'bob',
    pairId: 'pair-bob',
    acceptedAt: serverTimestamp()
  });

  await assertSucceeds(batch.commit());
});

test('third person cannot accept invite even if they know its ID', async () => {
  const db = env.authenticatedContext('charlie', {
    email: 'charlie@example.com',
    email_verified: true
  }).firestore();

  const batch = writeBatch(db);

  batch.set(doc(db, 'pairs', 'pair-charlie'), {
    members: ['alice', 'charlie'],
    status: 'active',
    inviteId: 'invite-charlie',
    createdAt: serverTimestamp()
  });

  batch.update(doc(db, 'users', 'alice'), {
    pairId: 'pair-charlie'
  });

  batch.update(doc(db, 'users', 'charlie'), {
    pairId: 'pair-charlie'
  });

  batch.update(doc(db, 'invites', 'invite-charlie'), {
    status: 'accepted',
    acceptedBy: 'charlie',
    pairId: 'pair-charlie',
    acceptedAt: serverTimestamp()
  });

  await assertFails(batch.commit());
});

after(async () => {
  await env.cleanup();
});
