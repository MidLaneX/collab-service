# Collaboration Service - End-to-End Encrypted Chat Application

A Spring Boot-based chat application backend featuring real-time messaging with end-to-end encryption, file sharing, and support for both private and group conversations.

## 🚀 Features

- **Real-time Messaging**: WebSocket + STOMP for instant communication
- **End-to-End Encryption**: AES-256-GCM encryption for messages and files
- **Private & Group Chat**: Support for one-on-one and group conversations  
- **File Sharing**: Encrypted file uploads to Cloudflare R2 storage
- **Message Persistence**: PostgreSQL for reliable message storage
- **Scalable Architecture**: Kafka for message processing and distribution
- **Typing Indicators**: Real-time typing status
- **Read Receipts**: Message delivery and read confirmation
- **Message Editing**: Edit and delete sent messages
- **File Management**: Upload, download, and manage shared files

## 🏗️ Architecture

```
┌─────────────────┐    ┌─────────────────┐    ┌─────────────────┐
│   Frontend      │    │   Spring Boot   │    │   PostgreSQL    │
│   (WebSocket)   │◄──►│   Application   │◄──►│   Database      │
└─────────────────┘    └─────────────────┘    └─────────────────┘
                              │
                              ▼
                       ┌─────────────────┐
                       │     Kafka       │
                       │   (Messages)    │
                       └─────────────────┘
                              │
                              ▼
                       ┌─────────────────┐
                       │  Cloudflare R2  │
                       │ (File Storage)  │
                       └─────────────────┘
```

## 🛠️ Technology Stack

- **Backend Framework**: Spring Boot 3.5.4
- **Real-time Communication**: WebSocket + STOMP
- **Message Queue**: Apache Kafka
- **Database**: PostgreSQL with JPA/Hibernate
- **File Storage**: Cloudflare R2 (S3-compatible)
- **Encryption**: AES-256-GCM (BouncyCastle)
- **Migration**: Flyway
- **Build Tool**: Maven

## 📋 Prerequisites

- Java 24 or higher
- PostgreSQL 12+
- Apache Kafka 2.8+
- Maven 3.6+
- Cloudflare R2 account (or S3-compatible storage)

## ⚙️ Configuration

### 1. Database Setup

Create a PostgreSQL database:
```sql
CREATE DATABASE collab_db;
CREATE USER collab_user WITH PASSWORD 'your_password';
GRANT ALL PRIVILEGES ON DATABASE collab_db TO collab_user;
```

### 2. Environment Variables

Set the following environment variables or update `application.yml`:

```bash
# Database
DB_USERNAME=collab_user
DB_PASSWORD=your_password

# Kafka
KAFKA_SERVERS=localhost:9092

# Cloudflare R2
R2_ENDPOINT=https://your-account-id.r2.cloudflarestorage.com
R2_ACCESS_KEY=your-access-key
R2_SECRET_KEY=your-secret-key
R2_BUCKET_NAME=collab-files
R2_REGION=auto
```

### 3. Cloudflare R2 Setup

1. Create a Cloudflare R2 bucket
2. Generate API tokens with appropriate permissions
3. Configure CORS settings for file uploads:

```json
[
  {
    "AllowedOrigins": ["*"],
    "AllowedMethods": ["GET", "PUT", "POST", "DELETE"],
    "AllowedHeaders": ["*"],
    "MaxAgeSeconds": 3000
  }
]
```

## 🚀 Getting Started

### 1. Clone and Build

```bash
git clone <repository-url>
cd collab_service
mvn clean install
```

### 2. Start Dependencies

```bash
# Start PostgreSQL (if using Docker)
docker run --name postgres -e POSTGRES_DB=collab_db -e POSTGRES_USER=collab_user -e POSTGRES_PASSWORD=your_password -p 5432:5432 -d postgres:13

# Start Kafka (if using Docker)
docker run --name kafka -p 9092:9092 -d confluentinc/cp-kafka:latest
```

### 3. Run Application

```bash
mvn spring-boot:run
```

The application will start on `http://localhost:8080`

## 📡 API Endpoints

### WebSocket Endpoints

- **Connection**: `ws://localhost:8080/ws`
- **Send Message**: `/app/chat.sendMessage`
- **Typing Indicator**: `/app/chat.typing`
- **Mark as Read**: `/app/chat.markAsRead`
- **Join Group**: `/app/chat.joinGroup`

### REST API Endpoints

#### Chat Messages
- `GET /api/chat/private/{userId1}/{userId2}` - Get private messages
- `GET /api/chat/group/{groupId}` - Get group messages
- `GET /api/chat/message/{messageId}` - Get specific message
- `PUT /api/chat/message/{messageId}` - Edit message
- `DELETE /api/chat/message/{messageId}` - Delete message
- `PUT /api/chat/message/{messageId}/read` - Mark as read
- `GET /api/chat/unread/{userId}` - Get unread messages
- `GET /api/chat/unread/count/{userId}` - Get unread count

#### File Management
- `POST /api/files/upload` - Upload file
- `GET /api/files/download/{fileId}` - Download file
- `GET /api/files/{fileId}/metadata` - Get file metadata
- `GET /api/files/user/{userId}` - Get user's files
- `DELETE /api/files/{fileId}` - Delete file
- `GET /api/files/preview/{fileId}` - Get file preview (images)

## 🔐 Security Features

### End-to-End Encryption

1. **Key Generation**: AES-256 keys generated per chat/group
2. **Message Encryption**: All messages encrypted before storage
3. **File Encryption**: Files encrypted before upload to R2
4. **Key Management**: Automatic key rotation and secure storage

### Message Flow

```
Client → Encrypt → WebSocket → Kafka → Database (encrypted)
                                ↓
Client ← Decrypt ← WebSocket ← Kafka ← Database (encrypted)
```

## 🧪 Testing

### WebSocket Testing with JavaScript

```javascript
const stompClient = new StompJs.Client({
  brokerURL: 'ws://localhost:8080/ws'
});

stompClient.onConnect = (frame) => {
  console.log('Connected: ' + frame);
  
  // Subscribe to private messages
  stompClient.subscribe('/user/queue/messages', (message) => {
    console.log('Received: ', JSON.parse(message.body));
  });
  
  // Send a message
  stompClient.publish({
    destination: '/app/chat.sendMessage',
    body: JSON.stringify({
      'senderId': 'user1',
      'recipientId': 'user2',
      'content': 'Hello!',
      'type': 'TEXT',
      'chatType': 'PRIVATE'
    })
  });
};

stompClient.activate();
```

### File Upload Testing

```bash
curl -X POST http://localhost:8080/api/files/upload \
  -F "file=@test.jpg" \
  -F "uploadedBy=user1" \
  -F "encrypt=true" \
  -F "chatId=user1:user2" \
  -F "chatType=PRIVATE"
```

## 📊 Monitoring

### Application Metrics

- WebSocket connections
- Message throughput
- Kafka consumer lag
- Database connection pool
- File upload/download rates

### Logging

The application uses structured logging with the following levels:
- `DEBUG`: WebSocket events, message processing
- `INFO`: User connections, file operations
- `ERROR`: Encryption failures, storage errors

## 🔧 Development

### Database Migrations

Flyway migrations are located in `src/main/resources/db/migration/`:
- `V1__Create_chat_tables.sql` - Initial database schema

### Adding New Features

1. **New Message Types**: Update `ChatMessage.MessageType` enum
2. **New Encryption**: Extend `EncryptionService`
3. **New WebSocket Events**: Add handlers in `WebSocketController`
4. **New REST Endpoints**: Add to respective controllers

## 🐳 Docker Deployment

### Build Docker Image

```bash
docker build -t collab-service .
```

### Docker Compose

```yaml
version: '3.8'
services:
  app:
    build: .
    ports:
      - "8080:8080"
    environment:
      - DB_USERNAME=collab_user
      - DB_PASSWORD=your_password
      - KAFKA_SERVERS=kafka:9092
    depends_on:
      - postgres
      - kafka

  postgres:
    image: postgres:13
    environment:
      POSTGRES_DB: collab_db
      POSTGRES_USER: collab_user
      POSTGRES_PASSWORD: your_password
    ports:
      - "5432:5432"

  kafka:
    image: confluentinc/cp-kafka:latest
    ports:
      - "9092:9092"
    environment:
      KAFKA_ZOOKEEPER_CONNECT: zookeeper:2181
      KAFKA_ADVERTISED_LISTENERS: PLAINTEXT://kafka:9092
```

## 🤝 Contributing

1. Fork the repository
2. Create a feature branch
3. Commit your changes
4. Push to the branch
5. Create a Pull Request

## 📄 License

This project is licensed under the MIT License - see the LICENSE file for details.

## 🆘 Support

For support and questions:
- Create an issue on GitHub
- Check the documentation
- Review the example implementations

## 🗺️ Roadmap

- [ ] User authentication and authorization
- [ ] Message reactions and threading
- [ ] Voice/video call integration
- [ ] Mobile push notifications
- [ ] Advanced file sharing (folders, permissions)
- [ ] Message search functionality
- [ ] User presence indicators
- [ ] Group management features
# collab-service
