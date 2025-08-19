// Rewritten real-time-test.js using @stomp/stompjs for better Node support

const { Client } = require('@stomp/stompjs');
const WebSocket = require('ws');

const WS_URL = 'ws://localhost:8090/ws';

function createStompClient(name) {
    return new Promise((resolve, reject) => {
        const client = new Client({
            brokerURL: WS_URL,
            connectHeaders: {},
            webSocketFactory: () => new WebSocket(WS_URL),
            debug: () => {},
            reconnectDelay: 0,
            heartbeatIncoming: 0,
            heartbeatOutgoing: 20000,
            onConnect: (frame) => {
                console.log(`${name} connected`);
                resolve(client);
            },
            onStompError: (frame) => {
                console.error(`${name} STOMP error:`, frame.headers['message'], frame.body);
                reject(new Error('STOMP error'));
            }
        });
        client.activate();
    });
}

// Helper function for delay
function sleep(ms) {
    return new Promise(resolve => setTimeout(resolve, ms));
}

(async () => {
    try {
        // Create and connect Alice's client
        const aliceClient = await createStompClient('Alice');

        // Alice subscribes to the public topic
        aliceClient.subscribe('/topic/public', (message) => {
            console.log('Alice received:', message.body);
        });

        // Wait for subscription to be established
        await sleep(1000);

        // Create and connect Bob's client
        const bobClient = await createStompClient('Bob');

        // Slight delay to ensure Bob is ready
        await sleep(500);

        // Bob sends a message to the application destination
        const msg = JSON.stringify({ sender: 'Bob', content: 'Hello, Alice!' });
        bobClient.publish({
            destination: '/app/chat.sendMessage',
            headers: { 'content-type': 'application/json' },
            body: msg
        });
        console.log('Bob sent message');

        // Wait for 5 seconds to allow message processing, then disconnect clients
        setTimeout(() => {
            aliceClient.deactivate();
            bobClient.deactivate();
            console.log('Clients disconnected');
            process.exit(0);
        }, 5000);
    } catch (err) {
        console.error('Error in messaging test:', err);
        process.exit(1);
    }
})();
