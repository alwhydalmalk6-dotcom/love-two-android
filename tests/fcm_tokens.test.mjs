import { readFileSync } from 'node:fs';
import {
  initializeTestEnvironment,
  assertSucceeds,
  assertFails
} from '@firebase/rules-unit-testing';
import test, { after } from 'node:test';
import {
  doc,
  setDoc,
  getDoc,
  deleteDoc,
  serverTimestamp
} from 'firebase/firestore';

const env = await initializeTestEnvironment({
  projectId: 'love-two-chat',
  firestore: {
    host: '127.0.0.1',
    port: 8081,
    rules: readFileSync('firestore.rules', 'utf8')
  }
});

test('user can register and manage their own FCM token', async () => {
  const alice = env.authenticatedContext('alice').firestore();
  const tokenRef = doc(alice, 'users/alice/fcmTokens/device1');

  await assertSucceeds(setDoc(tokenRef, {
    token: 'abcdefghijklmnopqrstuvwx123456',
    updatedAt: serverTimestamp()
  }));

  await assertSucceeds(getDoc(tokenRef));

  await assertSucceeds(setDoc(tokenRef, {
    token: 'zyxwvutsrqponmlkjihgfedcba654321',
    updatedAt: serverTimestamp()
  }));

  await assertSucceeds(deleteDoc(tokenRef));
});

test('partner and stranger cannot read or modify another user FCM token', async () => {
  const alice = env.authenticatedContext('alice').firestore();
  const bob = env.authenticatedContext('bob').firestore();
  const stranger = env.authenticatedContext('stranger').firestore();

  const tokenRef = doc(alice, 'users/alice/fcmTokens/device1');

  await env.withSecurityRulesDisabled(async context => {
    await setDoc(doc(context.firestore(), 'users/alice/fcmTokens/device1'), {
      token: 'abcdefghijklmnopqrstuvwx123456',
      updatedAt: new Date()
    });
  });

  await assertFails(getDoc(doc(bob, 'users/alice/fcmTokens/device1')));
  await assertFails(getDoc(doc(stranger, 'users/alice/fcmTokens/device1')));

  await assertFails(setDoc(doc(bob, 'users/alice/fcmTokens/device2'), {
    token: 'abcdefghijklmnopqrstuvwx123456',
    updatedAt: serverTimestamp()
  }));

  await assertFails(setDoc(doc(stranger, 'users/alice/fcmTokens/device2'), {
    token: 'abcdefghijklmnopqrstuvwx123456',
    updatedAt: serverTimestamp()
  }));
});

after(async () => {
  await env.cleanup();
});
