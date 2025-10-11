-- Additional database schema updates for better integration with user service
-- This migration updates the existing columns with better constraints and documentation

-- Update users table with better constraints
COMMENT ON COLUMN users.user_id IS 'Reference to user_id from user-service for cross-service integration';
COMMENT ON COLUMN users.profile_picture_url IS 'URL to user profile picture stored in cloud storage';

-- Update groups table with better constraints  
COMMENT ON COLUMN groups.group_id IS 'Reference to team_id from user-service for cross-service integration';

-- Add some helper functions for debugging
CREATE OR REPLACE FUNCTION get_user_by_service_id(service_user_id BIGINT)
RETURNS TABLE(id UUID, username VARCHAR, email VARCHAR, user_id BIGINT, profile_picture_url TEXT) AS $$
BEGIN
    RETURN QUERY
    SELECT u.id, u.username, u.email, u.user_id, u.profile_picture_url
    FROM users u
    WHERE u.user_id = service_user_id;
END;
$$ LANGUAGE plpgsql;

CREATE OR REPLACE FUNCTION get_group_by_service_id(service_group_id BIGINT)
RETURNS TABLE(id UUID, name VARCHAR, description TEXT, group_id BIGINT) AS $$
BEGIN
    RETURN QUERY
    SELECT g.id, g.name, g.description, g.group_id
    FROM groups g
    WHERE g.group_id = service_group_id;
END;
$$ LANGUAGE plpgsql;