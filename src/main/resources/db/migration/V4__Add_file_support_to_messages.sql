-- Add file support to private chat messages
ALTER TABLE private_chat_messages
ADD COLUMN file_id UUID,
ADD CONSTRAINT fk_private_message_file
    FOREIGN KEY (file_id)
    REFERENCES file_metadata(id)
    ON DELETE SET NULL;

-- Add file support to group chat messages
ALTER TABLE group_chat_messages
ADD COLUMN file_id UUID,
ADD CONSTRAINT fk_group_message_file
    FOREIGN KEY (file_id)
    REFERENCES file_metadata(id)
    ON DELETE SET NULL;

-- Create indexes for better query performance
CREATE INDEX idx_private_messages_file_id ON private_chat_messages(file_id);
CREATE INDEX idx_group_messages_file_id ON group_chat_messages(file_id);

COMMENT ON COLUMN private_chat_messages.file_id IS 'Reference to file metadata for file attachments';
COMMENT ON COLUMN group_chat_messages.file_id IS 'Reference to file metadata for file attachments';
