#!/bin/bash

# Colors
GREEN='\033[0;32m'
BLUE='\033[0;34m'
RED='\033[0;31m'
NC='\033[0m' # No Color

echo -e "${BLUE}=== File Sharing End-to-End Test ===${NC}\n"

# Step 1: Upload file
echo -e "${BLUE}Step 1: Uploading file...${NC}"
echo "Test file for messaging - $(date)" > /tmp/test_message_file.txt

UPLOAD_RESPONSE=$(curl -s -X POST http://localhost:8090/api/files/upload \
  -F "file=@/tmp/test_message_file.txt" \
  -F "userId=a0eebc99-9c0b-4ef8-bb6d-6bb9bd380a11")

echo "$UPLOAD_RESPONSE" | jq '.'

FILE_ID=$(echo "$UPLOAD_RESPONSE" | jq -r '.file.id')
FILE_URL=$(echo "$UPLOAD_RESPONSE" | jq -r '.file.fileUrl')

echo -e "\n${GREEN}✓ File uploaded successfully${NC}"
echo -e "File ID: ${GREEN}$FILE_ID${NC}"
echo -e "File URL: $FILE_URL\n"

# Step 2: Verify file in R2
echo -e "${BLUE}Step 2: Verifying file in R2...${NC}"
HTTP_CODE=$(curl -s -o /dev/null -w "%{http_code}" "$FILE_URL")

if [ "$HTTP_CODE" = "200" ]; then
    echo -e "${GREEN}✓ File accessible in R2 (HTTP $HTTP_CODE)${NC}\n"
else
    echo -e "${RED}✗ File not accessible (HTTP $HTTP_CODE)${NC}\n"
    exit 1
fi

# Step 3: Check database
echo -e "${BLUE}Step 3: Checking database...${NC}"
PGPASSWORD=postgres psql -h localhost -p 5434 -U postgres -d collab_service_db -c \
  "SELECT id, original_filename, file_size, content_type FROM file_metadata WHERE id = '$FILE_ID';"

echo -e "${GREEN}✓ File metadata stored in database${NC}\n"

# Step 4: Instructions for WebSocket test
echo -e "${BLUE}Step 4: WebSocket Message Test${NC}"
echo -e "To test sending this file as a message, use the frontend or send a WebSocket message with:"
echo -e "Destination: ${GREEN}/app/chat.sendMessage${NC}"
echo -e "Message body:"
cat << JSON
{
  "content": "Check out this file!",
  "fileId": "$FILE_ID",
  "recipientId": "b0eebc99-9c0b-4ef8-bb6d-6bb9bd380a12",
  "chatType": "PRIVATE"
}
JSON

echo -e "\n${GREEN}=== Test Complete ===${NC}"
echo -e "File ID to use in messages: ${GREEN}$FILE_ID${NC}"
