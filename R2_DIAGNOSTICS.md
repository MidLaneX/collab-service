# R2 Connection Test Guide

## Quick Test Commands

### 1. Start Backend (in separate terminal)
```bash
cd /home/parakrama/Documents/SEP/Backend/collab-service
./mvnw spring-boot:run
```

### 2. Test R2 Connection
```bash
# Test basic connectivity
curl http://localhost:8090/api/r2/diagnostics/test-connection | jq '.'

# Check configuration
curl http://localhost:8090/api/r2/diagnostics/config | jq '.'
```

### 3. Test File Upload
```bash
# Create test file
echo "Test file content" > /tmp/test.txt

# Upload (replace USER_ID with actual user UUID from database)
curl -X POST http://localhost:8090/api/files/upload \
  -F "file=@/tmp/test.txt" \
  -F "userId=YOUR_USER_ID_HERE" \
  | jq '.'
```

## Expected Results

### Successful Connection:
```json
{
  "status": "SUCCESS",
  "message": "R2 connection successful!",
  "endpoint": "https://29b097366768acab60aa77570aee4d41.r2.cloudflarestorage.com",
  "bucketName": "collab-files",
  "bucketExists": true,
  "objectCount": 0
}
```

### If Bucket Doesn't Exist:
```json
{
  "status": "BUCKET_NOT_FOUND",
  "message": "Bucket 'collab-files' does not exist"
}
```

**Solution:** Create bucket using Cloudflare dashboard or API:
```bash
curl https://api.cloudflare.com/client/v4/accounts/29b097366768acab60aa77570aee4d41/r2/buckets \
  -H 'Content-Type: application/json' \
  -H "Authorization: Bearer YOUR_CLOUDFLARE_API_TOKEN" \
  -d '{"name": "collab-files", "locationHint": "enam"}'
```

### If Connection Error:
```json
{
  "status": "ERROR",
  "message": "Connection refused",
  "errorType": "ConnectException"
}
```

**Possible Issues:**
1. **Wrong endpoint**: Check R2_ENDPOINT in .env
2. **Wrong credentials**: Verify R2_ACCESS_KEY and R2_SECRET_KEY
3. **Network issue**: Check internet connectivity
4. **Firewall**: Check if R2 endpoint is accessible

## Common Issues

### Issue 1: "Access Denied"
- Check R2_ACCESS_KEY and R2_SECRET_KEY are correct
- Verify API token has R2 permissions
- Check bucket permissions

### Issue 2: "Bucket Not Found"
- Create bucket in Cloudflare dashboard: R2 > Create bucket
- Or use API command above
- Ensure bucket name matches R2_BUCKET_NAME in .env

### Issue 3: "No Route to Host"  
- Check R2_ENDPOINT is correct: `https://ACCOUNT_ID.r2.cloudflarestorage.com`
- Your account ID: `29b097366768acab60aa77570aee4d41`
- Verify DNS resolution: `nslookup 29b097366768acab60aa77570aee4d41.r2.cloudflarestorage.com`

### Issue 4: "SSL Certificate Error"
- Update MinIO client library
- Check system time is correct
- Verify CA certificates are up to date

## Verify Bucket Exists in Cloudflare

1. Login to Cloudflare Dashboard
2. Go to R2 section
3. Check if `collab-files` bucket exists
4. If not, create it:
   - Click "Create bucket"
   - Name: `collab-files`
   - Location: Choose closest to your users
   - Click "Create bucket"

## Enable Public Access (Optional)

For development, you can make bucket public:

1. Go to bucket settings
2. Enable "Public Access"
3. Or use custom domain for production

## Test from Command Line

```bash
# Using AWS CLI (compatible with R2)
aws s3 ls \
  --endpoint-url https://29b097366768acab60aa77570aee4d41.r2.cloudflarestorage.com \
  --profile r2

# Configure profile first:
aws configure --profile r2
# Access Key: ecf4cf29962b6d3cf31db48a24fe1339
# Secret Key: b69b1b10cedc8a55dcdb08ca11af68415c6dd51ebc8835526675ec01b5bf2576
```

## Next Steps

1. Run diagnostics
2. Fix any connection issues
3. Test file upload
4. Verify file appears in R2 bucket
5. Test file download
