# Collab Service API Testing with Postman

This guide will help you set up and use the Postman collection to test the Collab Service APIs.

## Files Created

1. **Collab_Service_API_Tests.postman_collection.json** - The main collection with all API endpoints
2. **Collab_Service_Local.postman_environment.json** - Environment variables for local testing
3. **test-files/** - Sample files for upload testing
   - `test-document.txt` - Simple text file
   - `test-data.json` - JSON file with structured data

## Quick Setup

### 1. Import Collection and Environment

1. Open Postman
2. Click **Import** button
3. Drag and drop or select these files:
   - `Collab_Service_API_Tests.postman_collection.json`
   - `Collab_Service_Local.postman_environment.json`
4. Select the "Collab Service Local Environment" from the environment dropdown

### 2. Start Your Application

Make sure your Spring Boot application is running:

```bash
# Option 1: Using Maven
mvn spring-boot:run

# Option 2: Using VS Code task
# Use the "Build and Run Collab Service" task in VS Code
```

The application should be running on `http://localhost:9000`

### 3. Basic Testing Workflow

## API Endpoints Overview

### File Storage API (`/api/files`)
- **POST** `/upload` - Upload a file
- **GET** `/{fileId}/metadata` - Get file metadata
- **GET** `/download/{fileId}` - Download a file
- **GET** `/user/{userId}` - Get all files for a user
- **GET** `/preview/{fileId}` - Get image preview
- **DELETE** `/{fileId}` - Delete a file

### Chat API (`/api/chat`)
- **GET** `/private/{userId1}/{userId2}` - Get private messages
- **GET** `/group/{groupId}` - Get group messages
- **GET** `/message/{messageId}` - Get specific message
- **PUT** `/message/{messageId}/read` - Mark message as read
- **PUT** `/message/{messageId}` - Edit message
- **DELETE** `/message/{messageId}` - Delete message
- **GET** `/unread/count/{userId}` - Get unread message count
- **GET** `/unread/{userId}` - Get unread messages

## Testing Scenarios

### Scenario 1: File Upload and Management

1. **Upload a File**
   - Run "Upload File" request
   - Select a file from `test-files/` folder
   - The response will save `fileId` to environment variables

2. **Get File Metadata**
   - Run "Get File Metadata" request
   - Uses the `fileId` from previous step

3. **Download File**
   - Run "Download File" request
   - Verify the downloaded content matches original

4. **List User Files**
   - Run "Get User Files" request
   - Should show the uploaded file

5. **Delete File**
   - Run "Delete File" request
   - Cleans up the test file

### Scenario 2: Chat Message Testing

1. **Get Private Messages**
   - Run "Get Private Messages" request
   - Tests pagination and message retrieval

2. **Get Group Messages**
   - Run "Get Group Messages" request
   - Tests group chat functionality

3. **Message Operations**
   - Run "Get Message by ID" (may return 404 if no messages exist)
   - Run "Mark Message as Read"
   - Run "Edit Message"
   - Run "Delete Message"

4. **Unread Messages**
   - Run "Get Unread Message Count"
   - Run "Get Unread Messages"

### Scenario 3: Health Check

1. **Application Health**
   - Run "Application Health" request
   - Verifies the application is running

## Environment Variables

The collection uses these environment variables:

- `baseUrl` - Application base URL (default: http://localhost:9000)
- `testUserId` - Test user ID (default: testuser123)
- `testUserId2` - Second test user ID (default: testuser456)
- `testGroupId` - Test group ID (default: group123)
- `testMessageId` - Test message ID (UUID format)
- `fileId` - Dynamically set by file upload response

## Test Scripts

Each request includes test scripts that:
- Check response status codes
- Validate response structure
- Set environment variables for subsequent requests
- Verify data integrity

## Common Issues and Solutions

### 1. Connection Refused
- **Problem**: Cannot connect to localhost:9000
- **Solution**: Make sure your Spring Boot application is running

### 2. File Upload Fails
- **Problem**: File upload returns 500 error
- **Solution**: Check if:
  - Database is running and configured
  - Cloudflare R2 credentials are set
  - File size is within limits

### 3. Database Errors
- **Problem**: Chat API returns database errors
- **Solution**: 
  - Ensure PostgreSQL is running
  - Run database migrations
  - Check database connection settings

### 4. 404 Errors for Chat Endpoints
- **Problem**: Chat endpoints return 404
- **Solution**: 
  - This is normal if no messages exist in the database
  - Create some test data using WebSocket connections first

## Advanced Testing

### Custom Environment Variables

You can modify environment variables for different scenarios:

1. **Different Ports**: Change `baseUrl` for different environments
2. **Different Users**: Modify `testUserId` values
3. **Real Message IDs**: Replace `testMessageId` with actual message IDs from your database

### Running Tests in Sequence

Use Postman's Collection Runner to:
1. Select the entire collection or specific folders
2. Choose your environment
3. Set iterations and delays
4. Run automated test sequences

### Automation

For CI/CD integration, you can run these tests using Newman:

```bash
# Install Newman
npm install -g newman

# Run the collection
newman run Collab_Service_API_Tests.postman_collection.json \
  -e Collab_Service_Local.postman_environment.json \
  --reporters cli,json
```

## Test Data

### Database Preparation

For full testing, you might want to seed your database with:

```sql
-- Sample chat messages
INSERT INTO chat_messages (id, content, sender_id, chat_id, chat_type, created_at)
VALUES 
  ('550e8400-e29b-41d4-a716-446655440000', 'Hello World', 'testuser123', 'testuser123:testuser456', 'PRIVATE', NOW()),
  ('550e8400-e29b-41d4-a716-446655440001', 'Group message', 'testuser123', 'group123', 'GROUP', NOW());
```

### File Upload Testing

The collection includes requests for different file types:
- Text files (`.txt`)
- JSON files (`.json`)
- Images (if you add them to test-files/)
- PDFs (if you add them to test-files/)

## Monitoring and Debugging

### Response Inspection
- Check the **Tests** tab for test results
- Use **Console** tab for debugging test scripts
- Examine response **Headers** and **Body**

### Request Debugging
- Use **Pre-request Script** tab for setup logic
- Check **Params** tab for query parameters
- Verify **Headers** tab for correct content types

## Security Testing

The collection includes basic security scenarios:
- File access control (user-based download restrictions)
- Message editing permissions
- File deletion permissions

For production testing, consider adding:
- Authentication headers
- HTTPS endpoints
- Rate limiting tests
- Input validation tests

## Contributing

To extend this collection:
1. Add new requests to appropriate folders
2. Include test scripts for validation
3. Update environment variables as needed
4. Document new scenarios in this README

## Troubleshooting

### WebSocket Testing
The current collection focuses on REST APIs. For WebSocket testing:
- Use a WebSocket client like WebSocket King
- Connect to `ws://localhost:9000/ws`
- Send messages in the expected JSON format

### Database State
If tests fail due to missing data:
1. Check database tables exist (run migrations)
2. Verify test user IDs exist in your user table
3. Create sample messages if testing chat endpoints

### Environment Issues
- Verify environment is selected in Postman
- Check environment variable values
- Ensure variables are enabled
