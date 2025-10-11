#!/bin/bash

# Test R2 Connection and File Upload

echo "🔍 Testing Cloudflare R2 Connection..."
echo ""

# Test 1: Check environment variables
echo "1️⃣ Checking R2 Configuration..."
if [ -f .env ]; then
    echo "✅ .env file found"
    echo "R2_ENDPOINT: $(grep R2_ENDPOINT .env | cut -d'=' -f2)"
    echo "R2_BUCKET_NAME: $(grep R2_BUCKET_NAME .env | cut -d'=' -f2)"
    echo "R2_ACCESS_KEY: $(grep R2_ACCESS_KEY .env | cut -d'=' -f2 | head -c 20)..."
else
    echo "❌ .env file not found"
    exit 1
fi
echo ""

# Test 2: Upload test file
echo "2️⃣ Testing File Upload via API..."
echo "Creating test file..."
echo "This is a test file for R2 upload" > /tmp/test-r2-upload.txt

# Generate a test user ID (use existing one or create dummy)
TEST_USER_ID="123e4567-e89b-12d3-a456-426614174000"

echo "Uploading file to backend..."
RESPONSE=$(curl -s -X POST http://localhost:8090/api/files/upload \
  -F "file=@/tmp/test-r2-upload.txt" \
  -F "userId=$TEST_USER_ID" \
  -w "\nHTTP_STATUS:%{http_code}")

HTTP_STATUS=$(echo "$RESPONSE" | grep "HTTP_STATUS" | cut -d':' -f2)
BODY=$(echo "$RESPONSE" | sed '/HTTP_STATUS/d')

echo "HTTP Status: $HTTP_STATUS"
echo "Response:"
echo "$BODY" | jq '.' 2>/dev/null || echo "$BODY"
echo ""

if [ "$HTTP_STATUS" = "200" ]; then
    echo "✅ File upload successful!"
    
    # Extract file ID
    FILE_ID=$(echo "$BODY" | jq -r '.file.id' 2>/dev/null)
    FILE_URL=$(echo "$BODY" | jq -r '.file.fileUrl' 2>/dev/null)
    
    if [ "$FILE_ID" != "null" ] && [ -n "$FILE_ID" ]; then
        echo "File ID: $FILE_ID"
        echo "File URL: $FILE_URL"
        
        # Test 3: Verify file is accessible
        echo ""
        echo "3️⃣ Testing File Access..."
        echo "Attempting to download from R2..."
        
        if curl -s -f "$FILE_URL" > /dev/null 2>&1; then
            echo "✅ File is accessible from R2!"
            echo "URL: $FILE_URL"
        else
            echo "❌ File not accessible from R2"
            echo "URL attempted: $FILE_URL"
            echo ""
            echo "Possible issues:"
            echo "- Bucket not public"
            echo "- CORS not configured"
            echo "- R2 credentials incorrect"
        fi
    else
        echo "⚠️  Could not extract file ID from response"
    fi
else
    echo "❌ File upload failed!"
    echo "Possible issues:"
    echo "- Backend not running (http://localhost:8090)"
    echo "- R2 credentials incorrect"
    echo "- Bucket doesn't exist"
    echo "- Network connectivity to R2"
fi

# Cleanup
rm -f /tmp/test-r2-upload.txt

echo ""
echo "📋 Troubleshooting Steps if Failed:"
echo "1. Check backend logs: ./mvnw spring-boot:run"
echo "2. Verify R2 credentials in .env"
echo "3. Check bucket exists in Cloudflare dashboard"
echo "4. Verify bucket is public (R2 > bucket > Settings > Public Access)"
echo "5. Check CORS configuration (R2 > bucket > Settings > CORS)"
