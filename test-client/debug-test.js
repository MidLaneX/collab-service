const { Client } = require('@stomp/stompjs');
const WebSocket = require('ws');
Object.assign(global, { WebSocket });

async function testRealtimeMessaging() {
    const alice = 'a0eebc99-9c0b-4ef8-bb6d-6bb9bd380a11';
    const bob = 'b0eebc99-9c0b-4ef8-bb6d-6bb9bd380a12';
    
    const client = new Client({
        brokerURL: 'ws://localhost:8090/ws',
        connectHeaders: {
            userID: alice
        }
    });

    let messageReceived = false;
    let subscriptionConfirmed = false;

    client.onConnect = () => {
        console.log('✅ Alice connected');
        
        // Subscribe to private messages  
        const subscription = client.subscribe('/user/queue/messages', (message) => {
            messageReceived = true;
            const msg = JSON.parse(message.body);
            console.log('🎉 REAL-TIME MESSAGE RECEIVED!');
            console.log('   From:', msg.senderId);
            console.log('   To:', msg.recipientId);
            console.log('   Content:', msg.content);
            console.log('   Message ID:', msg.id);
            console.log('   Chat Type:', msg.chatType);
        });
        
        subscriptionConfirmed = true;
        console.log('✅ Subscribed to /user/queue/messages');
        
        setTimeout(() => {
            console.log('📤 Sending message from Alice to Bob...');
            client.publish({
                destination: '/app/chat.sendMessage',
                headers: { userID: alice },
                body: JSON.stringify({
                    senderId: alice,
                    recipientId: bob,
                    content: 'Testing real-time message delivery! 🎯',
                    type: 'TEXT',
                    chatType: 'PRIVATE'
                })
            });
        }, 2000);
        
        setTimeout(() => {
            if (!messageReceived) {
                console.log('❌ No message received after 7 seconds');
                console.log('🔍 Backend processed the message but client did not receive it');
                console.log('💡 This suggests an issue with the subscription destination or user mapping');
            } else {
                console.log('✅ Real-time messaging is working perfectly!');
            }
            client.deactivate();
            process.exit(messageReceived ? 0 : 1);
        }, 7000);
    };

    client.onWebSocketError = (error) => {
        console.error('❌ WebSocket error:', error);
    };

    client.onStompError = (frame) => {
        console.error('❌ STOMP error:', frame.headers['message']);
        console.error('   Body:', frame.body);
    };

    client.activate();
}

testRealtimeMessaging();
