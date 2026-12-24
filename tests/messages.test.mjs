import { readFileSync } from 'node:fs';
import { initializeTestEnvironment, assertSucceeds, assertFails } from '@firebase/rules-unit-testing';
import test, { before, after } from 'node:test';
import { doc, setDoc, getDoc, getDocs, collection, serverTimestamp } from 'firebase/firestore';

const env = await initializeTestEnvironment({
  projectId: 'love-two-chat',
  firestore: {
    host: '127.0.0.1',
    port: 8081,
    rules: readFileSync('firestore.rules', 'utf8')
  }
});

before(async () => {
  await env.clearFirestore();
  await env.withSecurityRulesDisabled(async context => {
    await setDoc(doc(context.firestore(), 'pairs/pair123'), {
      members: ['alice', 'bob'],
      status: 'active'
    });
  });
});

test('paired users can read and send messages', async () => {
  const alice = env.authenticatedContext('alice').firestore();
  const bob = env.authenticatedContext('bob').firestore();

  const message = doc(alice, 'pairs/pair123/messages/m1');

  await assertSucceeds(setDoc(message, {
    senderId: 'alice',
    text: 'Hello',
    createdAt: serverTimestamp()
  }));

  await assertSucceeds(getDoc(doc(bob, 'pairs/pair123/messages/m1')));
  await assertSucceeds(getDocs(collection(bob, 'pairs/pair123/messages')));
});

test('stranger cannot read or send messages', async () => {
  const stranger = env.authenticatedContext('stranger').firestore();

  await assertFails(
    getDoc(doc(stranger, 'pairs/pair123/messages/m1'))
  );

  await assertFails(
    setDoc(doc(stranger, 'pairs/pair123/messages/m2'), {
      senderId: 'stranger',
      text: 'Intruder',
      createdAt: serverTimestamp()
    })
  );
});

test('user cannot impersonate the other member', async () => {
  const alice = env.authenticatedContext('alice').firestore();

  await assertFails(
    setDoc(doc(alice, 'pairs/pair123/messages/fake'), {
      senderId: 'bob',
      text: 'Fake message',
      createdAt: serverTimestamp()
    })
  );
});

after(async () => {
  await env.cleanup();
});
