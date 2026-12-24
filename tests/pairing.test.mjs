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
  Timestamp,
  collection,
  getDocs,
  updateDoc
} from 'firebase/firestore';

const env = await initializeTestEnvironment({
  projectId: 'love-two-chat',
  firestore: {
    host: '127.0.0.1',
    port: 8081,
    rules: readFileSync('firestore.rules', 'utf8')
  }
});

before(async () => {
  await env.withSecurityRulesDisabled(async context => {
    const db = context.firestore();
    const now = Timestamp.now();
    const expiry = Timestamp.fromMillis(Date.now() + 86400000);

    for (const uid of ['alice', 'bob', 'charlie']) {
      await setDoc(doc(db, 'users', uid), {
        displayName: uid,
        email: `${uid}@example.com`,
        createdAt: now,
        updatedAt: now
      });
    }

    await setDoc(doc(db, 'invites', 'invite-bob'), {
      createdBy: 'alice',
      status: 'pending',
      createdAt: now,
      expiresAt: expiry
    });

    await setDoc(doc(db, 'invites', 'invite-charlie'), {
      createdBy: 'alice',
      status: 'pending',
      createdAt: now,
      expiresAt: expiry
    });

    await setDoc(doc(db, 'verificationRequests', 'charlie'), {
      uid: 'charlie',
      email: 'charlie@example.com',
      displayName: 'charlie',
      status: 'pending',
      createdAt: now
    });
  });
});

test('creator approval is required before the invited account becomes a pair member', async () => {
  const bob = env.authenticatedContext('bob', {
    email: 'bob@example.com', email_verified: true
  }).firestore();

  await assertSucceeds(updateDoc(doc(bob, 'invites/invite-bob'), {
    requestUid: 'bob',
    requestDisplayName: 'bob',
    requestStatus: 'waiting_creator',
    requestAt: serverTimestamp()
  }));

  const alice = env.authenticatedContext('alice', {
    email: 'alice@example.com', email_verified: true
  }).firestore();
  const batch = writeBatch(alice);
  batch.set(doc(alice, 'pairs', 'pair-bob'), {
    members: ['alice', 'bob'], status: 'active',
    inviteId: 'invite-bob', createdAt: serverTimestamp()
  });
  batch.update(doc(alice, 'users/alice'), { pairId: 'pair-bob' });
  batch.update(doc(alice, 'users/bob'), { pairId: 'pair-bob' });
  batch.update(doc(alice, 'invites/invite-bob'), {
    status: 'accepted', acceptedBy: 'bob', pairId: 'pair-bob',
    acceptedAt: serverTimestamp(), requestStatus: 'approved'
  });
  await assertSucceeds(batch.commit());
});

test('only the verified owner can review verification requests and grant badges', async () => {
  const owner = env.authenticatedContext('owner', {
    email: 'alwhydalmalk6@gmail.com',
    email_verified: true
  }).firestore();

  await assertSucceeds(getDocs(collection(owner, 'verificationRequests')));
  await assertSucceeds(updateDoc(doc(owner, 'users/charlie'), {
    isVerified: true,
    updatedAt: serverTimestamp()
  }));
  await assertSucceeds(updateDoc(doc(owner, 'verificationRequests/charlie'), {
    status: 'approved',
    reviewedAt: serverTimestamp()
  }));
});

test('ordinary verified user cannot grant a verification badge', async () => {
  const bob = env.authenticatedContext('bob', {
    email: 'bob@example.com',
    email_verified: true
  }).firestore();

  await assertFails(updateDoc(doc(bob, 'users/charlie'), {
    isVerified: true,
    updatedAt: serverTimestamp()
  }));
});

test('a third person who knows the link cannot create a pair without creator approval', async () => {
  const charlie = env.authenticatedContext('charlie', {
    email: 'charlie@example.com', email_verified: true
  }).firestore();

  // Charlie may send a request, but that does not add him to the pair.
  await assertSucceeds(updateDoc(doc(charlie, 'invites/invite-charlie'), {
    requestUid: 'charlie',
    requestDisplayName: 'charlie',
    requestStatus: 'waiting_creator',
    requestAt: serverTimestamp()
  }));

  const batch = writeBatch(charlie);
  batch.set(doc(charlie, 'pairs', 'pair-charlie'), {
    members: ['alice', 'charlie'], status: 'active',
    inviteId: 'invite-charlie', createdAt: serverTimestamp()
  });
  batch.update(doc(charlie, 'users/alice'), { pairId: 'pair-charlie' });
  batch.update(doc(charlie, 'users/charlie'), { pairId: 'pair-charlie' });
  batch.update(doc(charlie, 'invites/invite-charlie'), {
    status: 'accepted', acceptedBy: 'charlie', pairId: 'pair-charlie',
    acceptedAt: serverTimestamp(), requestStatus: 'approved'
  });
  await assertFails(batch.commit());
});

after(async () => {
  await env.cleanup();
});
