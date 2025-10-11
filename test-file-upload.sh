#!/bin/bash

# File Upload Test Script
# Tests the Cloudflare R2 file upload functionality

# Configuration
BASE_URL="http://localhost:8090"
USER_ID="a0eebc99-9c0b-4ef8-bb6d-6bb9bd380a11"  # Sample user from V1 migration

# Colors for output
GREEN='\033[0;32m'
RED='\033[0;31m'
YELLOW='\033[1;33m'
NC='\033[0m' # No Color

echo "====================================="
echo "File Upload Service Test Script"
echo "====================================="
echo ""

# Test 1: Upload a text file
echo -e "${YELLOW}Test 1: Upload a text file${NC}"
echo "Creating test file..."
echo "This is a test file for R2 upload" > /tmp/test-upload.txt

echo "Uploading file..."
UPLOAD_RESPONSE=$(curl -s -X POST "${BASE_URL}/api/files/upload" \
  -F "file=@/tmp/test-upload.txt" \
  -F "userId=${USER_ID}")

echo "Response: $UPLOAD_RESPONSE"

# Extract file ID from response
FILE_ID=$(echo $UPLOAD_RESPONSE | grep -oP '"id":"[^"]*"' | head -1 | cut -d'"' -f4)

if [ -n "$FILE_ID" ]; then
    echo -e "${GREEN}✓ File uploaded successfully${NC}"
    echo "File ID: $FILE_ID"
else
    echo -e "${RED}✗ File upload failed${NC}"
    exit 1
fi
echo ""

# Test 2: Get file metadata
echo -e "${YELLOW}Test 2: Get file metadata${NC}"
METADATA_RESPONSE=$(curl -s -X GET "${BASE_URL}/api/files/${FILE_ID}")
echo "Response: $METADATA_RESPONSE"

if echo $METADATA_RESPONSE | grep -q '"success":true'; then
    echo -e "${GREEN}✓ File metadata retrieved successfully${NC}"
else
    echo -e "${RED}✗ Failed to retrieve file metadata${NC}"
fi
echo ""

# Test 3: Get user files
echo -e "${YELLOW}Test 3: Get all user files${NC}"
USER_FILES_RESPONSE=$(curl -s -X GET "${BASE_URL}/api/files/user/${USER_ID}")
echo "Response: $USER_FILES_RESPONSE"

if echo $USER_FILES_RESPONSE | grep -q '"success":true'; then
    echo -e "${GREEN}✓ User files retrieved successfully${NC}"
else
    echo -e "${RED}✗ Failed to retrieve user files${NC}"
fi
echo ""

# Test 4: Generate presigned URL
echo -e "${YELLOW}Test 4: Generate presigned URL${NC}"
PRESIGNED_RESPONSE=$(curl -s -X GET "${BASE_URL}/api/files/${FILE_ID}/presigned-url?expiryMinutes=5")
echo "Response: $PRESIGNED_RESPONSE"

if echo $PRESIGNED_RESPONSE | grep -q '"success":true'; then
    echo -e "${GREEN}✓ Presigned URL generated successfully${NC}"
    PRESIGNED_URL=$(echo $PRESIGNED_RESPONSE | grep -oP '"presignedUrl":"[^"]*"' | cut -d'"' -f4)
    echo "Presigned URL: $PRESIGNED_URL"
else
    echo -e "${RED}✗ Failed to generate presigned URL${NC}"
fi
echo ""

# Test 5: Download file
echo -e "${YELLOW}Test 5: Download file${NC}"
curl -s -X GET "${BASE_URL}/api/files/download/${FILE_ID}" -o /tmp/test-download.txt

if [ -f /tmp/test-download.txt ]; then
    DOWNLOADED_CONTENT=$(cat /tmp/test-download.txt)
    if [ "$DOWNLOADED_CONTENT" == "This is a test file for R2 upload" ]; then
        echo -e "${GREEN}✓ File downloaded successfully and content matches${NC}"
    else
        echo -e "${RED}✗ Downloaded file content doesn't match${NC}"
    fi
else
    echo -e "${RED}✗ File download failed${NC}"
fi
echo ""

# Test 6: Delete file
echo -e "${YELLOW}Test 6: Delete file${NC}"
DELETE_RESPONSE=$(curl -s -X DELETE "${BASE_URL}/api/files/${FILE_ID}")
echo "Response: $DELETE_RESPONSE"

if echo $DELETE_RESPONSE | grep -q '"success":true'; then
    echo -e "${GREEN}✓ File deleted successfully${NC}"
else
    echo -e "${RED}✗ Failed to delete file${NC}"
fi
echo ""

# Cleanup
echo "Cleaning up temporary files..."
rm -f /tmp/test-upload.txt /tmp/test-download.txt

echo "====================================="
echo "Test completed!"
echo "====================================="
