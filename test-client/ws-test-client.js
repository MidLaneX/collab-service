const { Client } = require('@stomp/stompjs');
const WebSocket = require('ws');

// Configure WebSocket for Node.js
Object.assign(global, { WebSocket });

class WebSocketTester {
    constructor(url = 'ws://localhost:8090/ws') {
        this.url = url;
        this.client = null;
        this.connected = false;
    }

    connect(userId = 'testuser1') {
        return new Promise((resolve, reject) => {
            this.client = new Client({
                brokerURL: this.url,
                debug: (str) => console.log('STOMP Debug:', str),
                reconnectDelay: 5000,
                heartbeatIncoming: 4000,
                heartbeatOutgoing: 4000,
            });

            this.client.onConnect = (frame) => {
                console.log('✅ Connected:', frame.command);
                this.connected = true;
                this.setupSubscriptions(userId);
                resolve(frame);
            };

            this.client.onWebSocketError = (error) => {
                console.error('❌ WebSocket error:', error);
                reject(error);
            };

            this.client.onStompError = (frame) => {
                console.error('❌ STOMP error:', frame.headers['message']);
                reject(new Error(frame.body));
            };

            this.client.activate();
        });
    }

    setupSubscriptions(userId) {
        // Subscribe to private messages
        this.client.subscribe('/user/queue/messages', (message) => {
            console.log('📨 Private message received:', JSON.parse(message.body));
        });

        // Subscribe to group messages
        this.client.subscribe('/topic/group/testgroup', (message) => {
            console.log('👥 Group message received:', JSON.parse(message.body));
        });

        // Subscribe to typing indicators
        this.client.subscribe('/user/queue/typing', (message) => {
            console.log('✍️ Typing indicator:', JSON.parse(message.body));
        });

        // Subscribe to user status
        this.client.subscribe('/topic/user-status', (message) => {
            console.log('👤 User status:', JSON.parse(message.body));
        });

        // Send add user message
        this.sendAddUser(userId);
    }

    sendAddUser(username) {
        this.client.publish({
            destination: '/app/chat.addUser',
            body: JSON.stringify({
                username: username,
                status: 'ONLINE'
            })
        });
        console.log(`🔌 User ${username} added`);
    }

    sendPrivateMessage(senderId, recipientId, content) {
        const message = {
            senderId: senderId,
            senderName: senderId,
            content: content,
            type: 'TEXT',
            chatType: 'PRIVATE',
            recipientId: recipientId
        };

        this.client.publish({
            destination: '/app/chat.sendMessage',
            body: JSON.stringify(message)
        });
        console.log(`💬 Private message sent: ${content}`);
    }

    sendGroupMessage(senderId, groupId, content) {
        const message = {
            senderId: senderId,
            senderName: senderId,
            content: content,
            type: 'TEXT',
            chatType: 'GROUP',
            groupId: groupId
        };

        this.client.publish({
            destination: '/app/chat.sendMessage',
            body: JSON.stringify(message)
        });
        console.log(`👥 Group message sent: ${content}`);
    }

    sendTypingIndicator(chatId, chatType, isTyping) {
        this.client.publish({
            destination: '/app/chat.typing',
            body: JSON.stringify({
                chatId: chatId,
                chatType: chatType,
                isTyping: isTyping
            })
        });
        console.log(`✍️ Typing indicator sent: ${isTyping}`);
    }

    joinGroup(groupId, username) {
        this.client.publish({
            destination: '/app/chat.joinGroup',
            body: JSON.stringify({
                groupId: groupId,
                username: username
            })
        });
        console.log(`🚪 Joined group: ${groupId}`);
    }

    leaveGroup(groupId, username) {
        this.client.publish({
            destination: '/app/chat.leaveGroup',
            body: JSON.stringify({
                groupId: groupId,
                username: username
            })
        });
        console.log(`🚪 Left group: ${groupId}`);
    }

    disconnect() {
        if (this.client) {
            this.client.deactivate();
            this.connected = false;
            console.log('🔌 Disconnected');
        }
    }
}

// Test scenarios
async function runTests() {
    const tester = new WebSocketTester();
    
    try {
        console.log('🚀 Starting WebSocket tests...\n');

        // Test 1: Connect
        await tester.connect('testuser1');
        await new Promise(resolve => setTimeout(resolve, 1000));

        // Test 2: Send private message
        tester.sendPrivateMessage('testuser1', 'testuser2', 'Hello from automated test!');
        await new Promise(resolve => setTimeout(resolve, 1000));

        // Test 3: Send typing indicator
        tester.sendTypingIndicator('testuser1:testuser2', 'PRIVATE', true);
        await new Promise(resolve => setTimeout(resolve, 500));
        tester.sendTypingIndicator('testuser1:testuser2', 'PRIVATE', false);
        await new Promise(resolve => setTimeout(resolve, 1000));

        // Test 4: Join group and send group message
        tester.joinGroup('testgroup', 'testuser1');
        await new Promise(resolve => setTimeout(resolve, 1000));
        tester.sendGroupMessage('testuser1', 'testgroup', 'Hello group from automated test!');
        await new Promise(resolve => setTimeout(resolve, 1000));

        // Test 5: Leave group
        tester.leaveGroup('testgroup', 'testuser1');
        await new Promise(resolve => setTimeout(resolve, 1000));

        console.log('\n✅ All tests completed successfully!');

    } catch (error) {
        console.error('❌ Test failed:', error);
    } finally {
        tester.disconnect();
        process.exit(0);
    }
}

// Run tests if this file is executed directly
if (require.main === module) {
    runTests();
}

module.exports = WebSocketTester;
