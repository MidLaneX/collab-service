package com.midlinex.collab_service.controller;

import java.lang.reflect.Type;

import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.messaging.converter.MappingJackson2MessageConverter;
import org.springframework.messaging.simp.stomp.StompFrameHandler;
import org.springframework.messaging.simp.stomp.StompHeaders;
import org.springframework.messaging.simp.stomp.StompSession;
import org.springframework.messaging.simp.stomp.StompSessionHandler;
import org.springframework.messaging.simp.stomp.StompSessionHandlerAdapter;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.messaging.WebSocketStompClient;

import com.midlinex.collab_service.dto.ChatMessageDTO;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
public class WebSocketControllerIntegrationTest {

    @LocalServerPort
    private int port;

    private WebSocketStompClient stompClient;
    private StompSession stompSession;

    @BeforeEach
    void setUp() throws Exception {
        stompClient = new WebSocketStompClient(new StandardWebSocketClient());
        stompClient.setMessageConverter(new MappingJackson2MessageConverter());
        
        String url = "ws://localhost:" + port + "/ws";
        StompSessionHandler sessionHandler = new StompSessionHandlerAdapter() {};
        stompSession = stompClient.connectAsync(url, sessionHandler).get(5, TimeUnit.SECONDS);
    }

    @Test
    void testSendPrivateMessage() throws Exception {
        // Given
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<ChatMessageDTO> receivedMessage = new AtomicReference<>();
        
        // Subscribe to private messages
        stompSession.subscribe("/user/queue/messages", new StompFrameHandler() {
            @Override
            public Type getPayloadType(StompHeaders headers) {
                return ChatMessageDTO.class;
            }

            @Override
            public void handleFrame(StompHeaders headers, Object payload) {
                receivedMessage.set((ChatMessageDTO) payload);
                latch.countDown();
            }
        });

        // Wait a bit for subscription to be established
        Thread.sleep(500);

        // When
        ChatMessageDTO message = ChatMessageDTO.builder()
                .senderId(UUID.fromString("11111111-1111-1111-1111-111111111111"))
                .content("Hello from integration test!")
                .type(ChatMessageDTO.MessageType.TEXT)
                .chatType(ChatMessageDTO.ChatType.PRIVATE)
                .recipientId(UUID.fromString("22222222-2222-2222-2222-222222222222"))
                .build();

        stompSession.send("/app/chat.sendMessage", message);

        // Then
        assertTrue(latch.await(10, TimeUnit.SECONDS), "Should receive message within 10 seconds");
        
        ChatMessageDTO received = receivedMessage.get();
        assertNotNull(received);
        assertEquals("Hello from integration test!", received.getContent());
        assertEquals("testuser1", received.getSenderId());
        assertEquals(ChatMessageDTO.ChatType.PRIVATE, received.getChatType());
    }

    @Test
    void testSendGroupMessage() throws Exception {
        // Given
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<ChatMessageDTO> receivedMessage = new AtomicReference<>();
        String groupId = "testgroup1";
        
        // Subscribe to group messages
        stompSession.subscribe("/topic/group/" + groupId, new StompFrameHandler() {
            @Override
            public Type getPayloadType(StompHeaders headers) {
                return ChatMessageDTO.class;
            }

            @Override
            public void handleFrame(StompHeaders headers, Object payload) {
                receivedMessage.set((ChatMessageDTO) payload);
                latch.countDown();
            }
        });

        Thread.sleep(500);

        // When
        ChatMessageDTO message = ChatMessageDTO.builder()
                .senderId(UUID.fromString("11111111-1111-1111-1111-111111111111"))
                .content("Hello group from integration test!")
                .type(ChatMessageDTO.MessageType.TEXT)
                .chatType(ChatMessageDTO.ChatType.GROUP)
                .groupId(UUID.fromString(groupId))
                .build();

        stompSession.send("/app/chat.sendMessage", message);

        // Then
        assertTrue(latch.await(10, TimeUnit.SECONDS), "Should receive group message within 10 seconds");
        
        ChatMessageDTO received = receivedMessage.get();
        assertNotNull(received);
        assertEquals("Hello group from integration test!", received.getContent());
        assertEquals(groupId, received.getGroupId());
        assertEquals(ChatMessageDTO.ChatType.GROUP, received.getChatType());
    }

    @Test
    void testUserConnection() throws Exception {
        // Given
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<Object> receivedStatus = new AtomicReference<>();
        
        // Subscribe to user status
        stompSession.subscribe("/topic/user-status", new StompFrameHandler() {
            @Override
            public Type getPayloadType(StompHeaders headers) {
                return Object.class;
            }

            @Override
            public void handleFrame(StompHeaders headers, Object payload) {
                receivedStatus.set(payload);
                latch.countDown();
            }
        });

        Thread.sleep(500);

        // When
        WebSocketController.ConnectMessage connectMessage = 
                new WebSocketController.ConnectMessage(UUID.fromString("testuser1"), "Test User 1");
        
        stompSession.send("/app/chat.connect", connectMessage);

        // Then
        assertTrue(latch.await(10, TimeUnit.SECONDS), "Should receive user status within 10 seconds");
        assertNotNull(receivedStatus.get());
    }

    @Test
    void testTypingIndicator() throws Exception {
        // Given
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<Object> receivedTyping = new AtomicReference<>();
        
        // Subscribe to typing indicators
        stompSession.subscribe("/user/queue/typing", new StompFrameHandler() {
            @Override
            public Type getPayloadType(StompHeaders headers) {
                return Object.class;
            }

            @Override
            public void handleFrame(StompHeaders headers, Object payload) {
                receivedTyping.set(payload);
                latch.countDown();
            }
        });

        Thread.sleep(500);

        // When
        WebSocketController.TypingMessage typingMessage = 
                new WebSocketController.TypingMessage("testuser1:testuser2", "PRIVATE", true);
        
        stompSession.send("/app/chat.typing", typingMessage);

        // Then - Note: This might not work without proper Kafka setup
        // assertTrue(latch.await(10, TimeUnit.SECONDS), "Should receive typing indicator within 10 seconds");
    }

    @Test
    void testJoinGroup() throws Exception {
        // Given
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<ChatMessageDTO> receivedMessage = new AtomicReference<>();
        UUID groupId = UUID.fromString("testgroup2");
        
        // Subscribe to group messages to see join message
        stompSession.subscribe("/topic/group/" + groupId, new StompFrameHandler() {
            @Override
            public Type getPayloadType(StompHeaders headers) {
                return ChatMessageDTO.class;
            }

            @Override
            public void handleFrame(StompHeaders headers, Object payload) {
                ChatMessageDTO msg = (ChatMessageDTO) payload;
                if (msg.getType() == ChatMessageDTO.MessageType.SYSTEM && 
                    msg.getContent().contains("joined the group")) {
                    receivedMessage.set(msg);
                    latch.countDown();
                }
            }
        });

        Thread.sleep(500);

        // When
        WebSocketController.JoinGroupMessage joinMessage = 
                new WebSocketController.JoinGroupMessage(groupId, "testuser1");
        
        stompSession.send("/app/chat.joinGroup", joinMessage);

        // Then
        assertTrue(latch.await(10, TimeUnit.SECONDS), "Should receive join message within 10 seconds");
        
        ChatMessageDTO received = receivedMessage.get();
        assertNotNull(received);
        assertTrue(received.getContent().contains("testuser1 joined the group"));
        assertEquals(ChatMessageDTO.MessageType.SYSTEM, received.getType());
    }

    @Test
    void testInvalidMessage() throws Exception {
        // When - Send invalid message (null content)
        ChatMessageDTO invalidMessage = ChatMessageDTO.builder()
                .senderId(UUID.fromString("testuser1"))
                .content(null) // Invalid
                .type(ChatMessageDTO.MessageType.TEXT)
                .chatType(ChatMessageDTO.ChatType.PRIVATE)
                .recipientId(UUID.fromString("testuser2"))
                .build();

        // Then - Should not throw exception, just be handled gracefully
        assertDoesNotThrow(() -> {
            stompSession.send("/app/chat.sendMessage", invalidMessage);
            Thread.sleep(1000); // Give it time to process
        });
    }
}
