import { readFileSync } from 'node:fs';
import { initializeTestEnvironment, assertSucceeds, assertFails } from '@firebase/rules-unit-testing';
import test, { before, after } from 'node:test';
const PROJECT_ID = 'love-two-chat';
const env = await initializeTestEnvironment({ projectId: PROJECT_ID, firestore: { host: '127.0.0.1', port: 8081, rules: readFileSync('firestore.rules', 'utf8') } });
import { doc, setDoc, getDoc, serverTimestamp } from 'firebase/firestore';

test('presence privacy', async () => {
  const alice = env.authenticatedContext('alice', {
    phone_number: '+967711111111'
  }).firestore();

  const bob = env.authenticatedContext('bob', {
    phone_number: '+967722222222'
  }).firestore();

  const presence = doc(alice, 'presence/alice');

  await assertSucceeds(setDoc(presence, {
    online: true,
    updatedAt: serverTimestamp()
  }));

  await assertSucceeds(getDoc(presence));
  await assertFails(getDoc(doc(bob, 'presence/alice')));
});

after(async () => {
  await env.cleanup();
});
