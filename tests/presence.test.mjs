import { readFileSync } from 'node:fs';
import { initializeTestEnvironment, assertSucceeds, assertFails } from '@firebase/rules-unit-testing';
import test, { after } from 'node:test';
import { doc, setDoc, getDoc, serverTimestamp } from 'firebase/firestore';

const PROJECT_ID = 'love-two-chat';
const env = await initializeTestEnvironment({
  projectId: PROJECT_ID,
  firestore: {
    host: '127.0.0.1',
    port: 8080,
    rules: readFileSync('firestore.rules', 'utf8')
  }
});

test('presence privacy', async () => {
  const alice = env.authenticatedContext('presence-alice').firestore();
  const bob = env.authenticatedContext('presence-bob').firestore();
  const presence = doc(alice, 'presence/presence-alice');

  await assertSucceeds(setDoc(presence, {
    online: true,
    updatedAt: serverTimestamp()
  }));

  await assertSucceeds(getDoc(presence));
  await assertFails(getDoc(doc(bob, 'presence/presence-alice')));
});

after(async () => {
  await env.cleanup();
});
