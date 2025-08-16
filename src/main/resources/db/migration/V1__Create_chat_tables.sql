-- Enable UUID generation if not already enabled
CREATE EXTENSION IF NOT EXISTS "uuid-ossp";

----------------------------------------------------------------------------------------------------------

-- 👥 Users Table
-- Stores information about each registered user relevant to the messaging application.
-- User authentication and core user data are managed by a dedicated User Service.
CREATE TABLE IF NOT EXISTS users (
    id UUID PRIMARY KEY, -- Unique user ID (from User Service)
    username VARCHAR(255) NOT NULL UNIQUE, -- Unique username for display (synced from User Service)
    email VARCHAR(255) UNIQUE, -- User's email address (optional, if synced from User Service for display/contact)
    public_key TEXT, -- User's public key for End-to-End Encryption (E2EE) (synced from User Service or generated client-side and stored here)
    status VARCHAR(50) DEFAULT 'offline' CHECK (status IN ('online', 'offline', 'away', 'busy')), -- User's online status within the messaging context
    last_active_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP, -- Timestamp of last activity
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP, -- Timestamp when the user was created (synced from User Service)
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP -- Timestamp of last update (synced from User Service)
);

-- Indexes for users table
CREATE INDEX IF NOT EXISTS idx_users_username ON users(username);
CREATE INDEX IF NOT EXISTS idx_users_email ON users(email);
CREATE INDEX IF NOT EXISTS idx_users_status ON users(status);

----------------------------------------------------------------------------------------------------------

-- 🏘️ Groups Table
-- Stores information about chat groups.
CREATE TABLE IF NOT EXISTS groups (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(), -- Unique group ID (changed to UUID for consistency and better management)
    name VARCHAR(255) NOT NULL, -- Name of the group
    description TEXT, -- Optional description of the group
    created_by UUID NOT NULL, -- User ID of the group creator (changed to UUID)
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP, -- Timestamp when the group was created
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP, -- Timestamp of last update
    FOREIGN KEY (created_by) REFERENCES users(id) ON DELETE RESTRICT -- Prevent deleting user if they created a group
);

-- Indexes for groups table
CREATE INDEX IF NOT EXISTS idx_groups_name ON groups(name);
CREATE INDEX IF NOT EXISTS idx_groups_created_by ON groups(created_by);

----------------------------------------------------------------------------------------------------------

-- 🧑‍🤝‍🧑 Group Members Table
-- Junction table to manage which users belong to which groups.
CREATE TABLE IF NOT EXISTS group_members (
    group_id UUID NOT NULL,
    user_id UUID NOT NULL,
    joined_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP, -- Timestamp when the user joined the group
    role VARCHAR(50) DEFAULT 'member' CHECK (role IN ('member', 'admin')), -- User's role in the group
    PRIMARY KEY (group_id, user_id), -- Composite primary key
    FOREIGN KEY (group_id) REFERENCES groups(id) ON DELETE CASCADE, -- If group is deleted, remove members
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE -- If user is deleted, remove from groups
);

-- Indexes for group_members table
CREATE INDEX IF NOT EXISTS idx_group_members_group_id ON group_members(group_id);
CREATE INDEX IF NOT EXISTS idx_group_members_user_id ON group_members(user_id);

----------------------------------------------------------------------------------------------------------

-- 🔑 Encryption Keys Table
-- Manages encryption keys used for end-to-end encryption.
CREATE TABLE IF NOT EXISTS encryption_keys (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(), -- Unique ID for the encryption key
    key_data TEXT NOT NULL, -- The actual encryption key material (e.g., symmetric key, or encrypted symmetric key)
    chat_type VARCHAR(50) NOT NULL CHECK (chat_type IN ('PRIVATE', 'GROUP')), -- Type of chat this key is for
    chat_identifier VARCHAR(255) NOT NULL, -- For PRIVATE: concatenated user IDs (e.g., 'user1_user2'), For GROUP: group_id
    created_by UUID NOT NULL, -- User ID who created/initiated this key (changed to UUID)
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP, -- Timestamp when the key was generated
    expires_at TIMESTAMP, -- Optional timestamp for key expiration/rotation
    is_active BOOLEAN NOT NULL DEFAULT TRUE, -- Flag indicating if the key is currently active
    FOREIGN KEY (created_by) REFERENCES users(id) ON DELETE RESTRICT
);

-- Indexes for encryption_keys table
CREATE INDEX IF NOT EXISTS idx_encryption_keys_chat_type_identifier ON encryption_keys(chat_type, chat_identifier);
CREATE INDEX IF NOT EXISTS idx_encryption_keys_created_by ON encryption_keys(created_by);
CREATE INDEX IF NOT EXISTS idx_encryption_keys_is_active ON encryption_keys(is_active);
CREATE INDEX IF NOT EXISTS idx_encryption_keys_created_at ON encryption_keys(created_at);

----------------------------------------------------------------------------------------------------------

-- 🤝 Key Participants Table
-- Junction table to link encryption keys to the users who have access to them.
CREATE TABLE IF NOT EXISTS key_participants (
    key_id UUID NOT NULL,
    user_id UUID NOT NULL, -- Changed to UUID
    PRIMARY KEY (key_id, user_id), -- Composite primary key
    FOREIGN KEY (key_id) REFERENCES encryption_keys(id) ON DELETE CASCADE, -- If key is deleted, remove participants
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE -- If user is deleted, remove from key participants
);

-- Index for key_participants
CREATE INDEX IF NOT EXISTS idx_key_participants_user_id ON key_participants(user_id);

----------------------------------------------------------------------------------------------------------

-- 💬 Private Chat Messages Table
-- Stores messages exchanged in one-on-one private chats.
CREATE TABLE IF NOT EXISTS private_chat_messages (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(), -- Unique message ID
    sender_id UUID NOT NULL, -- User ID of the sender (added NOT NULL)
    recipient_id UUID NOT NULL, -- User ID of the recipient (changed from UUIDz to UUID, added NOT NULL)
    encrypted_content TEXT, -- Encrypted message content
    type VARCHAR(50) NOT NULL CHECK (type IN ('TEXT', 'FILE', 'IMAGE', 'SYSTEM')), -- Type of message
    encryption_key_id UUID, -- Foreign key to encryption_keys if message is encrypted
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP, -- Timestamp when the message was sent
    delivered_at TIMESTAMP, -- Timestamp when the message was delivered
    read_at TIMESTAMP, -- Timestamp when the message was read by the recipient
    is_edited BOOLEAN NOT NULL DEFAULT FALSE, -- Flag if message was edited
    edited_at TIMESTAMP, -- Timestamp of last edit
    FOREIGN KEY (sender_id) REFERENCES users(id) ON DELETE RESTRICT,
    FOREIGN KEY (recipient_id) REFERENCES users(id) ON DELETE RESTRICT,
    FOREIGN KEY (encryption_key_id) REFERENCES encryption_keys(id) ON DELETE SET NULL
);

-- Indexes for private_chat_messages
CREATE INDEX IF NOT EXISTS idx_private_chat_messages_sender_id ON private_chat_messages(sender_id);
CREATE INDEX IF NOT EXISTS idx_private_chat_messages_recipient_id ON private_chat_messages(recipient_id);
CREATE INDEX IF NOT EXISTS idx_private_chat_messages_created_at ON private_chat_messages(created_at);
CREATE INDEX IF NOT EXISTS idx_private_chat_messages_read_at ON private_chat_messages(read_at);
CREATE INDEX IF NOT EXISTS idx_private_chat_messages_type ON private_chat_messages(type);

----------------------------------------------------------------------------------------------------------

-- 📣 Group Chat Messages Table
-- Stores messages exchanged in group chats.
CREATE TABLE IF NOT EXISTS group_chat_messages (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(), -- Unique message ID
    sender_id UUID NOT NULL, -- User ID of the sender (changed to UUID)
    group_id UUID NOT NULL, -- Group ID where the message was sent (changed to UUID)
    encrypted_content TEXT, -- Encrypted message content
    type VARCHAR(50) NOT NULL CHECK (type IN ('TEXT', 'FILE', 'IMAGE', 'SYSTEM')), -- Type of message
    encryption_key_id UUID, -- Foreign key to encryption_keys if message is encrypted
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP, -- Timestamp when the message was sent
    is_edited BOOLEAN NOT NULL DEFAULT FALSE, -- Flag if message was edited
    edited_at TIMESTAMP, -- Timestamp of last edit
    FOREIGN KEY (sender_id) REFERENCES users(id) ON DELETE RESTRICT,
    FOREIGN KEY (group_id) REFERENCES groups(id) ON DELETE RESTRICT,
    FOREIGN KEY (encryption_key_id) REFERENCES encryption_keys(id) ON DELETE SET NULL
);

-- Indexes for group_chat_messages
CREATE INDEX IF NOT EXISTS idx_group_chat_messages_sender_id ON group_chat_messages(sender_id);
CREATE INDEX IF NOT EXISTS idx_group_chat_messages_group_id ON group_chat_messages(group_id);
CREATE INDEX IF NOT EXISTS idx_group_chat_messages_created_at ON group_chat_messages(created_at);
CREATE INDEX IF NOT EXISTS idx_group_chat_messages_type ON group_chat_messages(type);

----------------------------------------------------------------------------------------------------------

-- 📬 Message Recipients Table (for Group Messages)
-- Tracks delivery and read status for each recipient of a group message.
CREATE TABLE IF NOT EXISTS message_recipients (
    message_id UUID NOT NULL,
    recipient_id UUID NOT NULL, -- Changed to UUID
    delivered_at TIMESTAMP,
    read_at TIMESTAMP,
    PRIMARY KEY (message_id, recipient_id), -- Composite primary key
    FOREIGN KEY (message_id) REFERENCES group_chat_messages(id) ON DELETE CASCADE,
    FOREIGN KEY (recipient_id) REFERENCES users(id) ON DELETE CASCADE
);

-- Indexes for message_recipients
CREATE INDEX IF NOT EXISTS idx_message_recipients_message_id ON message_recipients(message_id);
CREATE INDEX IF NOT EXISTS idx_message_recipients_recipient_id ON message_recipients(recipient_id);
CREATE INDEX IF NOT EXISTS idx_message_recipients_read_at ON message_recipients(read_at);

----------------------------------------------------------------------------------------------------------

-- ☁️ File Metadata Table
-- Stores metadata about files uploaded to cloud storage, linked to messages.
CREATE TABLE IF NOT EXISTS file_metadata (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(), -- Unique ID for file metadata
    original_filename VARCHAR(500) NOT NULL, -- Original name of the file
    stored_filename VARCHAR(500) NOT NULL, -- Name used for storage in the cloud
    file_size BIGINT NOT NULL, -- Size of the file in bytes
    content_type VARCHAR(255) NOT NULL, -- MIME type of the file (e.g., 'image/jpeg', 'application/pdf')
    file_url VARCHAR(1000) NOT NULL, -- Public URL to access the file
    bucket_name VARCHAR(255) NOT NULL, -- Name of the cloud storage bucket
    object_key VARCHAR(1000) NOT NULL UNIQUE, -- Unique key/path of the object in the bucket
    uploaded_by UUID NOT NULL, -- User ID who uploaded the file (changed to UUID)
    private_message_id UUID, -- Foreign key to private_chat_messages (nullable)
    group_message_id UUID, -- Foreign key to group_chat_messages (nullable)
    is_encrypted BOOLEAN NOT NULL DEFAULT FALSE, -- Flag if the file content itself is encrypted at rest
    encryption_key_id UUID, -- Foreign key to encryption_keys if the file is encrypted
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP, -- Timestamp when the file was uploaded
    expires_at TIMESTAMP, -- Optional expiration timestamp for temporary files

    -- Constraint to ensure file is linked to either a private or group message, but not both
    CONSTRAINT chk_message_link CHECK (
        (private_message_id IS NOT NULL AND group_message_id IS NULL) OR
        (private_message_id IS NULL AND group_message_id IS NOT NULL) OR
        (private_message_id IS NULL AND group_message_id IS NULL) -- Allows files not yet linked to a message
    ),
    FOREIGN KEY (uploaded_by) REFERENCES users(id) ON DELETE RESTRICT,
    FOREIGN KEY (private_message_id) REFERENCES private_chat_messages(id) ON DELETE SET NULL,
    FOREIGN KEY (group_message_id) REFERENCES group_chat_messages(id) ON DELETE SET NULL,
    FOREIGN KEY (encryption_key_id) REFERENCES encryption_keys(id) ON DELETE SET NULL
);

-- Indexes for file_metadata
CREATE INDEX IF NOT EXISTS idx_file_metadata_uploaded_by ON file_metadata(uploaded_by);
CREATE INDEX IF NOT EXISTS idx_file_metadata_private_message_id ON file_metadata(private_message_id);
CREATE INDEX IF NOT EXISTS idx_file_metadata_group_message_id ON file_metadata(group_message_id);
CREATE INDEX IF NOT EXISTS idx_file_metadata_created_at ON file_metadata(created_at);
CREATE INDEX IF NOT EXISTS idx_file_metadata_expires_at ON file_metadata(expires_at);
CREATE INDEX IF NOT EXISTS idx_file_metadata_content_type ON file_metadata(content_type);


----------------------------------------------------------------------------------------------------------
-- 📚 Sample Data (Optional)
----------------------------------------------------------------------------------------------------------

-- Clean up existing tables to avoid conflicts if running multiple times
TRUNCATE TABLE file_metadata, message_recipients, group_chat_messages, private_chat_messages, key_participants, encryption_keys, group_members, groups, users CASCADE;

-- Insert Sample Users
INSERT INTO users (id, username, email, public_key, status) VALUES
('a0eebc99-9c0b-4ef8-bb6d-6bb9bd380a11', 'AliceSmith', 'alice@example.com', '-----BEGIN PUBLIC KEY-----AlicePublicKey-----END PUBLIC KEY-----', 'online'),
('b0eebc99-9c0b-4ef8-bb6d-6bb9bd380a12', 'BobJohnson', 'bob@example.com', '-----BEGIN PUBLIC KEY-----BobPublicKey-----END PUBLIC KEY-----', 'online'),
('c0eebc99-9c0b-4ef8-bb6d-6bb9bd380a13', 'CharlieBrown', 'charlie@example.com', '-----BEGIN PUBLIC KEY-----CharliePublicKey-----END PUBLIC KEY-----', 'offline');

-- Insert Sample Groups
INSERT INTO groups (id, name, description, created_by) VALUES
('d0eebc99-9c0b-4ef8-bb6d-6bb9bd380a14', 'Dev Team Chat', 'Discussions for the development team', 'a0eebc99-9c0b-4ef8-bb6d-6bb9bd380a11'),
('e0eebc99-9c0b-4ef8-bb6d-6bb9bd380a15', 'Friends Hangout', 'Casual chat for friends', 'b0eebc99-9c0b-4ef8-bb6d-6bb9bd380a12');

-- Insert Sample Group Members
INSERT INTO group_members (group_id, user_id, role) VALUES
('d0eebc99-9c0b-4ef8-bb6d-6bb9bd380a14', 'a0eebc99-9c0b-4ef8-bb6d-6bb9bd380a11', 'admin'),
('d0eebc99-9c0b-4ef8-bb6d-6bb9bd380a14', 'b0eebc99-9c0b-4ef8-bb6d-6bb9bd380a12', 'member'),
('e0eebc99-9c0b-4ef8-bb6d-6bb9bd380a15', 'a0eebc99-9c0b-4ef8-bb6d-6bb9bd380a11', 'member'),
('e0eebc99-9c0b-4ef8-bb6d-6bb9bd380a15', 'b0eebc99-9c0b-4ef8-bb6d-6bb9bd380a12', 'admin'),
('e0eebc99-9c0b-4ef8-bb6d-6bb9bd380a15', 'c0eebc99-9c0b-4ef8-bb6d-6bb9bd380a13', 'member');

-- Insert Sample Encryption Keys
-- (These would typically be generated client-side, but for schema demo, we'll insert dummy data)
-- key_data here would be the symmetric session key, encrypted with the relevant public keys.
-- For example, 'private_key_data_alice_bob_123' would actually be the symmetric session key for Alice-Bob chat,
-- encrypted once with Alice's public key and once with Bob's public key, and stored in a way that
-- each can retrieve their encrypted version. For simplicity, we're just showing a placeholder.
INSERT INTO encryption_keys (id, key_data, chat_type, chat_identifier, created_by, is_active) VALUES
('f0eebc99-9c0b-4ef8-bb6d-6bb9bd380a16', 'encrypted_symmetric_key_for_alice_bob_chat', 'PRIVATE', 'a0eebc99-9c0b-4ef8-bb6d-6bb9bd380a11_b0eebc99-9c0b-4ef8-bb6d-6bb9bd380a12', 'a0eebc99-9c0b-4ef8-bb6d-6bb9bd380a11', TRUE),
('a0eebc99-9c0b-4ef8-bb6d-6bb9bd380a17', 'encrypted_symmetric_key_for_dev_team_group', 'GROUP', 'd0eebc99-9c0b-4ef8-bb6d-6bb9bd380a14', 'a0eebc99-9c0b-4ef8-bb6d-6bb9bd380a11', TRUE);

-- Insert Sample Key Participants (linking users to the keys they can access)
-- These entries signify that 'user1_id' and 'user2_id' can access the private chat key,
-- and 'user1_id' and 'user2_id' can access the group chat key.
INSERT INTO key_participants (key_id, user_id) VALUES
('f0eebc99-9c0b-4ef8-bb6d-6bb9bd380a16', 'a0eebc99-9c0b-4ef8-bb6d-6bb9bd380a11'),
('f0eebc99-9c0b-4ef8-bb6d-6bb9bd380a16', 'b0eebc99-9c0b-4ef8-bb6d-6bb9bd380a12'),
('a0eebc99-9c0b-4ef8-bb6d-6bb9bd380a17', 'a0eebc99-9c0b-4ef8-bb6d-6bb9bd380a11'),
('a0eebc99-9c0b-4ef8-bb6d-6bb9bd380a17', 'b0eebc99-9c0b-4ef8-bb6d-6bb9bd380a12');


-- Insert Sample Private Chat Messages
-- content is NULL as it's encrypted, encrypted_content holds the actual ciphertext
INSERT INTO private_chat_messages (sender_id, recipient_id, encrypted_content, type, encryption_key_id) VALUES
('a0eebc99-9c0b-4ef8-bb6d-6bb9bd380a11', 'b0eebc99-9c0b-4ef8-bb6d-6bb9bd380a12', 'encrypted_message_from_alice_to_bob_1', 'TEXT', 'f0eebc99-9c0b-4ef8-bb6d-6bb9bd380a16'),
('b0eebc99-9c0b-4ef8-bb6d-6bb9bd380a12', 'a0eebc99-9c0b-4ef8-bb6d-6bb9bd380a11', 'encrypted_message_from_bob_to_alice_1', 'TEXT', 'f0eebc99-9c0b-4ef8-bb6d-6bb9bd380a16');


-- Insert Sample Group Chat Messages
-- content is NULL as it's encrypted, encrypted_content holds the actual ciphertext
INSERT INTO group_chat_messages (sender_id, group_id, encrypted_content, type, encryption_key_id) VALUES
('a0eebc99-9c0b-4ef8-bb6d-6bb9bd380a11', 'd0eebc99-9c0b-4ef8-bb6d-6bb9bd380a14', 'encrypted_group_message_from_alice_1', 'TEXT', 'a0eebc99-9c0b-4ef8-bb6d-6bb9bd380a17'),
('b0eebc99-9c0b-4ef8-bb6d-6bb9bd380a12', 'd0eebc99-9c0b-4ef8-bb6d-6bb9bd380a14', 'encrypted_group_message_from_bob_1', 'TEXT', 'a0eebc99-9c0b-4ef8-bb6d-6bb9bd380a17');

-- Insert Sample Message Recipients (for group messages)
-- Assuming the first group message UUID is group_msg1_id from the previous insert
INSERT INTO message_recipients (message_id, recipient_id, delivered_at, read_at) VALUES
((SELECT id FROM group_chat_messages WHERE sender_id = 'a0eebc99-9c0b-4ef8-bb6d-6bb9bd380a11' AND group_id = 'd0eebc99-9c0b-4ef8-bb6d-6bb9bd380a14' LIMIT 1), 'b0eebc99-9c0b-4ef8-bb6d-6bb9bd380a12', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
((SELECT id FROM group_chat_messages WHERE sender_id = 'a0eebc99-9c0b-4ef8-bb6d-6bb9bd380a11' AND group_id = 'd0eebc99-9c0b-4ef8-bb6d-6bb9bd380a14' LIMIT 1), 'c0eebc99-9c0b-4ef8-bb6d-6bb9bd380a13', CURRENT_TIMESTAMP, NULL);


-- Insert Sample File Metadata
INSERT INTO file_metadata (original_filename, stored_filename, file_size, content_type, file_url, bucket_name, object_key, uploaded_by, private_message_id, is_encrypted, encryption_key_id) VALUES
('document.pdf', 'doc_abc_123.pdf', 102400, 'application/pdf', 'https://cloudstorage.com/bucket/doc_abc_123.pdf', 'my-chat-files', 'doc_abc_123.pdf', 'a0eebc99-9c0b-4ef8-bb6d-6bb9bd380a11', (SELECT id FROM private_chat_messages WHERE sender_id = 'a0eebc99-9c0b-4ef8-bb6d-6bb9bd380a11' AND recipient_id = 'b0eebc99-9c0b-4ef8-bb6d-6bb9bd380a12' LIMIT 1), TRUE, 'f0eebc99-9c0b-4ef8-bb6d-6bb9bd380a16');

INSERT INTO file_metadata (original_filename, stored_filename, file_size, content_type, file_url, bucket_name, object_key, uploaded_by, group_message_id, is_encrypted, encryption_key_id) VALUES
('team_photo.jpg', 'photo_xyz_456.jpg', 512000, 'image/jpeg', 'https://cloudstorage.com/bucket/photo_xyz_456.jpg', 'my-chat-files', 'photo_xyz_456.jpg', 'b0eebc99-9c0b-4ef8-bb6d-6bb9bd380a12', (SELECT id FROM group_chat_messages WHERE sender_id = 'b0eebc99-9c0b-4ef8-bb6d-6bb9bd380a12' AND group_id = 'd0eebc99-9c0b-4ef8-bb6d-6bb9bd380a14' LIMIT 1), TRUE, 'a0eebc99-9c0b-4ef8-bb6d-6bb9bd380a17');
