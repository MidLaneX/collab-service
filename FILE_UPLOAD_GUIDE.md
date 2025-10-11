# File Upload Service - Cloudflare R2 Integration

This document describes the file upload functionality using Cloudflare R2 storage.

## Overview

The collaboration service now supports file uploads using Cloudflare R2 (S3-compatible) storage. Files are uploaded to R2 and metadata is stored in the PostgreSQL database.

## Configuration

### Environment Variables

Add the following to your `.env` file:

```bash
# Cloudflare R2 Configuration
R2_ENDPOINT=https://29b097366768acab60aa77570aee4d41.r2.cloudflarestorage.com
R2_ACCESS_KEY=your_access_key
R2_SECRET_KEY=your_secret_key
R2_BUCKET_NAME=collab-files
R2_REGION=auto
R2_PUBLIC_URL=https://pub-13ef0829669840098595156063e9a01e.r2.dev
```

### R2 Bucket Configuration

- **Bucket Name**: `collab-files`
- **Location**: Asia-Pacific (APAC)
- **S3 API Endpoint**: `https://29b097366768acab60aa77570aee4d41.r2.cloudflarestorage.com`
- **Public Development URL**: `https://pub-13ef0829669840098595156063e9a01e.r2.dev`

**Important**: The Public Development URL is rate-limited and should only be used for development. For production, connect a custom domain to your R2 bucket.

## API Endpoints

### 1. Upload File

**POST** `/api/files/upload`

Upload a file to Cloudflare R2.

**Request:**
- Content-Type: `multipart/form-data`
- Parameters:
  - `file`: The file to upload (required)
  - `userId`: UUID of the user uploading the file (required)

**Response:**
```json
{
  "success": true,
  "message": "File uploaded successfully",
  "file": {
    "id": "uuid",
    "originalFilename": "document.pdf",
    "storedFilename": "1234567890_abc123.pdf",
    "fileSize": 1024000,
    "contentType": "application/pdf",
    "fileUrl": "https://pub-13ef0829669840098595156063e9a01e.r2.dev/uploads/user-id/1234567890_abc123.pdf",
    "bucketName": "collab-files",
    "objectKey": "uploads/user-id/1234567890_abc123.pdf",
    "uploadedById": "user-uuid",
    "uploadedByUsername": "username",
    "isEncrypted": false,
    "createdAt": "2025-01-11T10:00:00Z"
  }
}
```

**Error Response:**
```json
{
  "success": false,
  "error": "Error message"
}
```

### 2. Download File

**GET** `/api/files/download/{fileId}`

Download a file from Cloudflare R2.

**Response:**
- File content as stream with appropriate content-type headers

### 3. Get File Metadata

**GET** `/api/files/{fileId}`

Get metadata for a specific file.

**Response:**
```json
{
  "success": true,
  "file": {
    "id": "uuid",
    "originalFilename": "document.pdf",
    ...
  }
}
```

### 4. Get User Files

**GET** `/api/files/user/{userId}`

Get all files uploaded by a specific user.

**Response:**
```json
{
  "success": true,
  "files": [
    {
      "id": "uuid",
      "originalFilename": "document.pdf",
      ...
    }
  ]
}
```

### 5. Delete File

**DELETE** `/api/files/{fileId}`

Delete a file from R2 and remove its metadata.

**Response:**
```json
{
  "success": true,
  "message": "File deleted successfully"
}
```

### 6. Generate Presigned URL

**GET** `/api/files/{fileId}/presigned-url?expiryMinutes=60`

Generate a temporary presigned URL for secure file access.

**Parameters:**
- `expiryMinutes`: URL expiry time in minutes (default: 60)

**Response:**
```json
{
  "success": true,
  "presignedUrl": "https://...",
  "expiryMinutes": 60
}
```

## File Upload Configuration

Maximum file size: **50MB**

Supported in `application.yml`:
```yaml
spring:
  servlet:
    multipart:
      enabled: true
      max-file-size: 50MB
      max-request-size: 50MB
      file-size-threshold: 2MB
```

## Frontend Integration

The frontend uses the `BackendFileService` to upload files:

```typescript
import { backendFileService } from './services';

// Upload file
const result = await backendFileService.uploadFile(
  file,
  userId,
  (progress) => {
    console.log(`Upload progress: ${progress.percentage}%`);
  }
);

if (result.success) {
  console.log('File URL:', result.fileUrl);
  console.log('File ID:', result.fileId);
}
```

## File Storage Structure

Files are stored in R2 with the following structure:

```
collab-files/
└── uploads/
    └── {userId}/
        └── {timestamp}_{uuid}.{extension}
```

Example: `uploads/a0eebc99-9c0b-4ef8-bb6d-6bb9bd380a11/1736589600000_abc12345.pdf`

## Database Schema

File metadata is stored in the `file_metadata` table:

```sql
CREATE TABLE file_metadata (
    id UUID PRIMARY KEY,
    original_filename VARCHAR(500) NOT NULL,
    stored_filename VARCHAR(500) NOT NULL,
    file_size BIGINT NOT NULL,
    content_type VARCHAR(255) NOT NULL,
    file_url VARCHAR(1000) NOT NULL,
    bucket_name VARCHAR(255) NOT NULL,
    object_key VARCHAR(1000) NOT NULL UNIQUE,
    uploaded_by UUID NOT NULL,
    private_message_id UUID,
    group_message_id UUID,
    is_encrypted BOOLEAN DEFAULT FALSE,
    encryption_key_id UUID,
    created_at TIMESTAMPTZ DEFAULT CURRENT_TIMESTAMP,
    expires_at TIMESTAMPTZ
);
```

## Testing

### Using cURL

```bash
# Upload file
curl -X POST http://localhost:8090/api/files/upload \
  -F "file=@/path/to/file.pdf" \
  -F "userId=a0eebc99-9c0b-4ef8-bb6d-6bb9bd380a11"

# Download file
curl -X GET http://localhost:8090/api/files/download/{fileId} \
  -o downloaded_file.pdf

# Get file metadata
curl -X GET http://localhost:8090/api/files/{fileId}

# Delete file
curl -X DELETE http://localhost:8090/api/files/{fileId}
```

### Using Postman

1. Create a new POST request to `http://localhost:8090/api/files/upload`
2. Set the body type to `form-data`
3. Add a field named `file` and select a file
4. Add a field named `userId` with a valid UUID
5. Send the request

## Production Considerations

1. **Custom Domain**: Replace the public development URL with a custom domain for production
2. **CORS Configuration**: Update the CORS settings in the controller for production URLs
3. **Rate Limiting**: Implement rate limiting for file uploads
4. **Virus Scanning**: Consider adding virus scanning for uploaded files
5. **File Type Validation**: Implement server-side file type validation
6. **Access Control**: Add authorization checks to ensure users can only access their own files or files shared with them

## Troubleshooting

### Upload Fails with "File is empty"
- Ensure the file is being sent as `multipart/form-data`
- Check that the file size is not 0

### "Failed to upload file to R2"
- Verify R2 credentials are correct
- Check that the bucket exists and is accessible
- Ensure the R2 endpoint is correct

### File URL not accessible
- Verify the public development URL is enabled in Cloudflare R2 dashboard
- For production, ensure custom domain is properly configured
- Use presigned URLs for private/temporary access

## Security Notes

1. All file uploads require a valid user ID
2. Files are stored with unique names to prevent overwriting
3. File metadata includes ownership information
4. Presigned URLs can be used for temporary access
5. Consider implementing encryption for sensitive files

## Future Enhancements

- [ ] Add support for file encryption
- [ ] Implement file compression for large files
- [ ] Add support for file versioning
- [ ] Implement automatic file cleanup for expired files
- [ ] Add thumbnail generation for images
- [ ] Implement chunked uploads for very large files
