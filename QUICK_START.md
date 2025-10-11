# Quick Start Guide - File Upload with Cloudflare R2

This guide will help you get the file upload functionality running.

## Prerequisites

- Java 21 or higher
- Maven 3.9+
- PostgreSQL database running
- Cloudflare R2 bucket configured
- Environment variables configured

## Step 1: Verify Environment Variables

Check your `.env` file has the following:

```bash
# Database
COLLAB_DB_HOST=localhost
COLLAB_DB_PORT=5434
COLLAB_DB_NAME=collab_service_db
COLLAB_DB_USERNAME=postgres
COLLAB_DB_PASSWORD=postgres

# Service
COLLAB_SERVICE_PORT=8090

# Cloudflare R2
R2_ENDPOINT=https://29b097366768acab60aa77570aee4d41.r2.cloudflarestorage.com
R2_ACCESS_KEY=ecf4cf29962b6d3cf31db48a24fe1339
R2_SECRET_KEY=b69b1b10cedc8a55dcdb08ca11af68415c6dd51ebc8835526675ec01b5bf2576
R2_BUCKET_NAME=collab-files
R2_REGION=auto
R2_PUBLIC_URL=https://pub-13ef0829669840098595156063e9a01e.r2.dev
```

## Step 2: Build the Project

```bash
cd /home/parakrama/Documents/SEP/Backend/collab-service
./mvnw clean package -DskipTests
```

Expected output: `BUILD SUCCESS`

## Step 3: Start the Service

```bash
./mvnw spring-boot:run
```

Wait for the message:
```
Started CollabServiceApplication in X.XXX seconds
```

## Step 4: Verify Service is Running

```bash
curl http://localhost:8090/actuator/health
```

Expected response:
```json
{"status":"UP"}
```

## Step 5: Test File Upload

### Option A: Use the Test Script

```bash
chmod +x test-file-upload.sh
./test-file-upload.sh
```

This will automatically test all endpoints.

### Option B: Manual Test with cURL

```bash
# Create a test file
echo "Hello World" > test.txt

# Upload the file
curl -X POST http://localhost:8090/api/files/upload \
  -F "file=@test.txt" \
  -F "userId=a0eebc99-9c0b-4ef8-bb6d-6bb9bd380a11"
```

Expected response:
```json
{
  "success": true,
  "message": "File uploaded successfully",
  "file": {
    "id": "...",
    "originalFilename": "test.txt",
    "fileUrl": "https://pub-13ef0829669840098595156063e9a01e.r2.dev/uploads/...",
    ...
  }
}
```

### Option C: Use Postman

1. Import `File_Upload_API.postman_collection.json`
2. Open "1. Upload File" request
3. Select a file to upload
4. Click "Send"

## Step 6: Access Uploaded File

Copy the `fileUrl` from the upload response and paste it in your browser:

```
https://pub-13ef0829669840098595156063e9a01e.r2.dev/uploads/...
```

The file should download or display in your browser.

## Step 7: Test from Frontend

1. Start the frontend application:
```bash
cd /home/parakrama/Documents/SEP/Frontend/Messaging-app
npm start
```

2. Open the app in browser
3. Navigate to a chat
4. Try uploading a file
5. The file should upload to R2 and display in the chat

## Troubleshooting

### Service won't start

**Check database:**
```bash
psql -h localhost -p 5434 -U postgres -d collab_service_db
```

**Check environment variables:**
```bash
cd /home/parakrama/Documents/SEP/Backend/collab-service
cat .env
```

### Upload fails

**Check R2 credentials:**
- Verify `R2_ACCESS_KEY` and `R2_SECRET_KEY`
- Test connection to R2 endpoint

**Check logs:**
```bash
tail -f logs/spring.log
```

### File URL not accessible

**Enable Public Development URL:**
1. Go to Cloudflare R2 dashboard
2. Select `collab-files` bucket
3. Enable "Public Development URL"

**Or use presigned URL:**
```bash
curl http://localhost:8090/api/files/{fileId}/presigned-url
```

### Database migration errors

**Run Flyway migration manually:**
```bash
./mvnw flyway:migrate
```

**Check migration status:**
```bash
./mvnw flyway:info
```

## Common Commands

```bash
# Build project
./mvnw clean package -DskipTests

# Run project
./mvnw spring-boot:run

# Run with specific profile
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev

# Check health
curl http://localhost:8090/actuator/health

# View logs
tail -f logs/spring.log

# Test file upload
./test-file-upload.sh
```

## Next Steps

1. **For Development:**
   - Test all API endpoints
   - Integrate with frontend
   - Test file upload in chat messages

2. **For Production:**
   - Add custom domain to R2 bucket
   - Update CORS configuration
   - Implement file validation
   - Add virus scanning
   - Implement rate limiting

## Files Created

- ✅ `FileMetadataRepository.java` - Database repository
- ✅ `FileStorageService.java` - R2 upload/download service
- ✅ `FileController.java` - REST API endpoints
- ✅ `CloudflareR2Config.java` - Updated with publicUrl
- ✅ `application.yml` - Updated with multipart config
- ✅ `.env` - Updated with R2_PUBLIC_URL
- ✅ `FILE_UPLOAD_GUIDE.md` - Complete API documentation
- ✅ `R2_INTEGRATION_SUMMARY.md` - Integration summary
- ✅ `test-file-upload.sh` - Automated test script
- ✅ `File_Upload_API.postman_collection.json` - Postman collection
- ✅ `QUICK_START.md` - This file

## Support

For issues or questions:
1. Check the logs in `logs/spring.log`
2. Review `FILE_UPLOAD_GUIDE.md` for detailed API documentation
3. Review `R2_INTEGRATION_SUMMARY.md` for implementation details
4. Run the test script to verify setup: `./test-file-upload.sh`

## Success Indicators

✅ Project builds successfully
✅ Service starts without errors
✅ Health check returns UP
✅ Test script passes all tests
✅ Files upload to R2
✅ File URLs are accessible
✅ Frontend can upload files

You're all set! 🎉
