# File Storage API Test Collection

This document contains all the API endpoints available for testing the file storage service.

## Base URL
```
http://localhost:9000/api/files
```

## Prerequisites
1. Make sure your application is running
2. PostgreSQL database is set up
3. Cloudflare R2 credentials are configured
4. Required environment variables are set

## API Endpoints

### 1. Upload File
Upload a file with optional encryption.

**Endpoint:** `POST /api/files/upload`

**Parameters:**
- `file` (required): The file to upload (multipart/form-data)
- `uploadedBy` (required): User ID who is uploading the file
- `messageId` (optional): Associated message ID
- `encrypt` (optional): Whether to encrypt the file (default: true)
- `chatId` (optional): Chat ID for encryption context
- `chatType` (optional): Type of chat (PRIVATE/GROUP)

**cURL Example:**
```bash
curl -X POST http://localhost:9000/api/files/upload \
  -H "Content-Type: multipart/form-data" \
  -F "file=@/path/to/your/test-file.pdf" \
  -F "uploadedBy=user123" \
  -F "messageId=550e8400-e29b-41d4-a716-446655440000" \
  -F "encrypt=true" \
  -F "chatId=user123:user456" \
  -F "chatType=PRIVATE"
```

**Example Response:**
```json
{
  "fileId": "123e4567-e89b-12d3-a456-426614174000",
  "originalFilename": "test-file.pdf",
  "fileUrl": "https://your-r2-endpoint.com/collab-files/files/2025-08-06/uuid.pdf",
  "fileSize": 1024000,
  "contentType": "application/pdf",
  "isEncrypted": true,
  "message": "File uploaded successfully"
}
```

### 2. Download File
Download a file by its ID.

**Endpoint:** `GET /api/files/download/{fileId}`

**Parameters:**
- `fileId` (path): The file ID to download
- `userId` (query): User ID requesting the download

**cURL Example:**
```bash
curl -X GET "http://localhost:9000/api/files/download/123e4567-e89b-12d3-a456-426614174000?userId=user123" \
  -H "Accept: application/octet-stream" \
  --output downloaded-file.pdf
```

### 3. Get File Metadata
Get metadata information about a file.

**Endpoint:** `GET /api/files/{fileId}/metadata`

**Parameters:**
- `fileId` (path): The file ID

**cURL Example:**
```bash
curl -X GET http://localhost:9000/api/files/123e4567-e89b-12d3-a456-426614174000/metadata \
  -H "Accept: application/json"
```

**Example Response:**
```json
{
  "fileId": "123e4567-e89b-12d3-a456-426614174000",
  "originalFilename": "test-file.pdf",
  "fileSize": 1024000,
  "contentType": "application/pdf",
  "fileUrl": "https://your-r2-endpoint.com/collab-files/files/2025-08-06/uuid.pdf",
  "uploadedBy": "user123",
  "isEncrypted": true,
  "createdAt": "2025-08-06T10:30:00"
}
```

### 4. Get User Files
Get all files uploaded by a specific user.

**Endpoint:** `GET /api/files/user/{userId}`

**Parameters:**
- `userId` (path): The user ID

**cURL Example:**
```bash
curl -X GET http://localhost:9000/api/files/user/user123 \
  -H "Accept: application/json"
```

### 5. Delete File
Delete a file by its ID.

**Endpoint:** `DELETE /api/files/{fileId}`

**Parameters:**
- `fileId` (path): The file ID to delete
- `userId` (query): User ID requesting the deletion

**cURL Example:**
```bash
curl -X DELETE "http://localhost:9000/api/files/123e4567-e89b-12d3-a456-426614174000?userId=user123" \
  -H "Accept: application/json"
```

**Example Response:**
```json
{
  "message": "File deleted successfully"
}
```

### 6. Get File Preview
Get a preview of an image file.

**Endpoint:** `GET /api/files/preview/{fileId}`

**Parameters:**
- `fileId` (path): The file ID
- `userId` (query): User ID requesting the preview

**cURL Example:**
```bash
curl -X GET "http://localhost:9000/api/files/preview/123e4567-e89b-12d3-a456-426614174000?userId=user123" \
  -H "Accept: image/*" \
  --output preview-image.jpg
```

## Test Files

Create these test files in your project directory for testing:

### Small Text File
```bash
echo "This is a test file for upload" > test-small.txt
```

### Sample PDF (if you don't have one)
```bash
echo "PDF test content" > test.pdf
```

### Sample Image (create a simple image or use any existing image)

## Environment Variables Required

Make sure these environment variables are set:

```bash
export DB_HOST=localhost
export DB_PORT=5432
export DB_NAME=collab
export DB_USERNAME=your_db_user
export DB_PASSWORD=your_db_password
export R2_ENDPOINT=https://your-account-id.r2.cloudflarestorage.com
export R2_ACCESS_KEY=your_r2_access_key
export R2_SECRET_KEY=your_r2_secret_key
export R2_BUCKET_NAME=collab-files
export R2_REGION=auto
export KAFKA_SERVERS=localhost:9092
```

## Testing Scenarios

### Scenario 1: Basic File Upload and Download
1. Upload a small text file
2. Get the file metadata
3. Download the file
4. Verify the content matches

### Scenario 2: Encrypted File Handling
1. Upload a file with encryption enabled
2. Download the file with the correct user ID
3. Try downloading with a different user ID (should fail)

### Scenario 3: File Management
1. Upload multiple files for a user
2. List all files for that user
3. Delete one file
4. Verify the list is updated

### Scenario 4: Image Preview
1. Upload an image file
2. Get the preview
3. Verify the preview is returned correctly

### Scenario 5: Error Handling
1. Try to upload a file that exceeds the size limit
2. Try to upload a file with disallowed content type
3. Try to download a non-existent file
4. Try to delete a file with wrong user ID

## Postman Collection

If you prefer using Postman, import this collection structure:

1. Create a new collection named "File Storage API"
2. Add requests for each endpoint above
3. Set environment variables for base URL and test data
4. Create test scripts to validate responses

## Automated Testing

For automated testing, you can use the test files created and run these commands in sequence:

```bash
# 1. Upload a file and capture the file ID
FILE_ID=$(curl -s -X POST http://localhost:9000/api/files/upload \
  -F "file=@test-small.txt" \
  -F "uploadedBy=testuser" \
  -F "encrypt=false" | jq -r '.fileId')

# 2. Get metadata
curl -s http://localhost:9000/api/files/$FILE_ID/metadata | jq

# 3. Download the file
curl -s "http://localhost:9000/api/files/download/$FILE_ID?userId=testuser" -o downloaded.txt

# 4. Compare files
diff test-small.txt downloaded.txt

# 5. Clean up
curl -s -X DELETE "http://localhost:9000/api/files/$FILE_ID?userId=testuser"
```

## Error Codes

- `200 OK`: Successful operation
- `400 Bad Request`: Invalid request parameters
- `404 Not Found`: File not found
- `500 Internal Server Error`: Server error (check logs)

## Troubleshooting

1. **File upload fails**: Check R2 credentials and bucket configuration
2. **Encryption errors**: Verify encryption service and key management
3. **Database errors**: Check PostgreSQL connection and schema
4. **Large file uploads**: Verify server upload limits and R2 limits
