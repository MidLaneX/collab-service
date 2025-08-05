-- Create chat_messages table
CREATE TABLE IF NOT EXISTS chat_messages (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    sender_id VARCHAR(255) NOT NULL,
    sender_name VARCHAR(255) NOT NULL,
    content TEXT NOT NULL,
    encrypted_content TEXT,
    type VARCHAR(50) NOT NULL CHECK (type IN ('TEXT', 'FILE', 'IMAGE', 'SYSTEM')),
    chat_type VARCHAR(50) NOT NULL CHECK (chat_type IN ('PRIVATE', 'GROUP')),
    recipient_id VARCHAR(255),
    group_id VARCHAR(255),
    file_url VARCHAR(1000),
    file_name VARCHAR(500),
    file_size BIGINT,
    file_type VARCHAR(255),
    encryption_key_id UUID,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    delivered_at TIMESTAMP,
    read_at TIMESTAMP,
    is_edited BOOLEAN NOT NULL DEFAULT FALSE,
    edited_at TIMESTAMP,
    
    -- Constraints
    CONSTRAINT chk_private_message CHECK (
        (chat_type = 'PRIVATE' AND recipient_id IS NOT NULL AND group_id IS NULL) OR
        (chat_type = 'GROUP' AND group_id IS NOT NULL)
    )
);

-- Create indexes for chat_messages
CREATE INDEX IF NOT EXISTS idx_chat_messages_sender_id ON chat_messages(sender_id);
CREATE INDEX IF NOT EXISTS idx_chat_messages_recipient_id ON chat_messages(recipient_id);
CREATE INDEX IF NOT EXISTS idx_chat_messages_group_id ON chat_messages(group_id);
CREATE INDEX IF NOT EXISTS idx_chat_messages_created_at ON chat_messages(created_at);
CREATE INDEX IF NOT EXISTS idx_chat_messages_type ON chat_messages(type);
CREATE INDEX IF NOT EXISTS idx_chat_messages_chat_type ON chat_messages(chat_type);
CREATE INDEX IF NOT EXISTS idx_chat_messages_read_at ON chat_messages(read_at);

-- Create message_recipients table for group message recipients
CREATE TABLE IF NOT EXISTS message_recipients (
    message_id UUID NOT NULL,
    recipient_id VARCHAR(255) NOT NULL,
    PRIMARY KEY (message_id, recipient_id),
    FOREIGN KEY (message_id) REFERENCES chat_messages(id) ON DELETE CASCADE
);

-- Create file_metadata table
CREATE TABLE IF NOT EXISTS file_metadata (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    original_filename VARCHAR(500) NOT NULL,
    stored_filename VARCHAR(500) NOT NULL,
    file_size BIGINT NOT NULL,
    content_type VARCHAR(255) NOT NULL,
    file_url VARCHAR(1000) NOT NULL,
    bucket_name VARCHAR(255) NOT NULL,
    object_key VARCHAR(1000) NOT NULL UNIQUE,
    uploaded_by VARCHAR(255) NOT NULL,
    message_id UUID,
    is_encrypted BOOLEAN NOT NULL DEFAULT FALSE,
    encryption_key_id UUID,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    expires_at TIMESTAMP,
    
    -- Foreign key constraint
    FOREIGN KEY (message_id) REFERENCES chat_messages(id) ON DELETE SET NULL
);

-- Create indexes for file_metadata
CREATE INDEX IF NOT EXISTS idx_file_metadata_uploaded_by ON file_metadata(uploaded_by);
CREATE INDEX IF NOT EXISTS idx_file_metadata_message_id ON file_metadata(message_id);
CREATE INDEX IF NOT EXISTS idx_file_metadata_created_at ON file_metadata(created_at);
CREATE INDEX IF NOT EXISTS idx_file_metadata_expires_at ON file_metadata(expires_at);
CREATE INDEX IF NOT EXISTS idx_file_metadata_content_type ON file_metadata(content_type);

-- Create encryption_keys table
CREATE TABLE IF NOT EXISTS encryption_keys (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    key_data TEXT NOT NULL,
    chat_type VARCHAR(50) NOT NULL CHECK (chat_type IN ('PRIVATE', 'GROUP')),
    chat_id VARCHAR(255) NOT NULL,
    created_by VARCHAR(255) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    expires_at TIMESTAMP,
    is_active BOOLEAN NOT NULL DEFAULT TRUE
);

-- Create indexes for encryption_keys
CREATE INDEX IF NOT EXISTS idx_encryption_keys_chat_type_id ON encryption_keys(chat_type, chat_id);
CREATE INDEX IF NOT EXISTS idx_encryption_keys_created_by ON encryption_keys(created_by);
CREATE INDEX IF NOT EXISTS idx_encryption_keys_is_active ON encryption_keys(is_active);
CREATE INDEX IF NOT EXISTS idx_encryption_keys_created_at ON encryption_keys(created_at);

-- Create key_participants table for encryption key participants
CREATE TABLE IF NOT EXISTS key_participants (
    key_id UUID NOT NULL,
    user_id VARCHAR(255) NOT NULL,
    PRIMARY KEY (key_id, user_id),
    FOREIGN KEY (key_id) REFERENCES encryption_keys(id) ON DELETE CASCADE
);

-- Create index for key_participants
CREATE INDEX IF NOT EXISTS idx_key_participants_user_id ON key_participants(user_id);

-- Add foreign key constraints for encryption keys
ALTER TABLE chat_messages 
ADD CONSTRAINT fk_chat_messages_encryption_key 
FOREIGN KEY (encryption_key_id) REFERENCES encryption_keys(id) ON DELETE SET NULL;

ALTER TABLE file_metadata 
ADD CONSTRAINT fk_file_metadata_encryption_key 
FOREIGN KEY (encryption_key_id) REFERENCES encryption_keys(id) ON DELETE SET NULL;
