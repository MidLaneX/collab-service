-- Add integer columns for user_id and group_id for reference purposes
-- Also add profile_picture_url column

-- Add user_id (bigint) column to users table for reference from user service
ALTER TABLE users ADD COLUMN user_id BIGINT;

-- Add group_id (bigint) column to groups table for reference from user service  
ALTER TABLE groups ADD COLUMN group_id BIGINT;

-- Add profile_picture_url column to users table
ALTER TABLE users ADD COLUMN profile_picture_url TEXT;

-- Create indexes for better performance
CREATE INDEX idx_users_user_id ON users(user_id);
CREATE INDEX idx_groups_group_id ON groups(group_id);

-- Add unique constraints to ensure one-to-one mapping
ALTER TABLE users ADD CONSTRAINT uk_users_user_id UNIQUE (user_id);
ALTER TABLE groups ADD CONSTRAINT uk_groups_group_id UNIQUE (group_id);
