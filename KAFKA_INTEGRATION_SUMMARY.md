# Kafka Event Listeners Implementation - Collab Service

## Overview
The collab service has been successfully configured with Kafka listeners to automatically synchronize data from the user service. This enables real-time integration between user management and collaboration features.

## Implemented Kafka Listeners

### 1. User Registration Listener
- **Topic**: `user-registered`
- **Event**: `UserRegisteredEvent`
- **Functionality**: 
  - Creates a new user in the collab service database when a user registers in the user service
  - Maps user service `userId` to collab service for cross-service integration
  - Sets up initial user profile with status, timestamps, and profile picture URL

### 2. Team Creation Listener
- **Topic**: `team-created`
- **Event**: `TeamCreatedEvent`
- **Functionality**:
  - Creates a corresponding group in the collab service when a team is created in the user service
  - Maps team service `teamId` to collab service `groupId`
  - Automatically adds the team creator as an admin member of the group

### 3. Member Added to Team Listener
- **Topic**: `member-added-to-team`
- **Event**: `MemberAddedToTeamEvent`
- **Functionality**:
  - Adds team members to the corresponding group in collab service
  - Preserves role information from the user service
  - Prevents duplicate member additions

### 4. Team Member Removed Listener
- **Topic**: `team-member-removed`
- **Event**: `TeamMemberRemovedEvent`
- **Functionality**:
  - Removes members from groups when they are removed from teams
  - Cleans up group membership data

### 5. Team Member Added (Alternative) Listener
- **Topic**: `team-member-added`
- **Event**: `TeamMemberAddedEvent`
- **Functionality**:
  - Alternative event handler for team member additions
  - Includes additional metadata like team name, organization name, user email, etc.
  - Provides more comprehensive event data for complex integrations

## Database Schema Integration

### User Table Mapping
- `user_id` (BIGINT): References the user service user ID
- `profile_picture_url`: Synced from user service
- Status tracking for online/offline presence

### Group Table Mapping
- `group_id` (BIGINT): References the user service team ID
- Maintains team structure and hierarchy from user service

### Group Members Table
- Junction table managing user-group relationships
- Role preservation from user service team roles
- Automatic cleanup on member removal

## Configuration

### Kafka Consumer Configuration
```yaml
spring:
  kafka:
    bootstrap-servers: ${KAFKA_BOOTSTRAP_SERVERS:localhost:9092}
    consumer:
      group-id: collab-service-group
      auto-offset-reset: earliest
      key-deserializer: org.apache.kafka.common.serialization.StringDeserializer
      value-deserializer: org.springframework.kafka.support.serializer.JsonDeserializer
```

### Event Type Mapping
The service correctly maps the following event types:
- `UserRegisteredEvent`
- `TeamCreatedEvent`
- `MemberAddedToTeamEvent`
- `TeamMemberRemovedEvent`
- `TeamMemberAddedEvent`

## Error Handling
- Comprehensive logging for all Kafka events
- Transaction management to ensure data consistency
- Graceful handling of duplicate events
- Proper exception propagation for debugging

## Benefits
1. **Real-time Synchronization**: Immediate reflection of user service changes in collab service
2. **Data Consistency**: Automatic maintenance of user and team relationships
3. **Scalability**: Event-driven architecture supports distributed system growth
4. **Reliability**: Transaction management ensures data integrity
5. **Monitoring**: Detailed logging for troubleshooting and monitoring

## Usage
Once both services are running and connected to Kafka:
1. User registrations in user service automatically create users in collab service
2. Team creation in user service automatically creates groups in collab service
3. Team membership changes are instantly reflected in collab service groups
4. Chat and collaboration features work seamlessly with up-to-date user and group data

## Files Modified/Created
1. `KafkaEventListenerService.java` - Main listener implementation (enhanced)
2. `TeamMemberAddedEvent.java` - New DTO for additional event type
3. `application.yml` - Updated Kafka configuration
4. Existing DTOs verified and confirmed working:
   - `UserRegisteredEvent.java`
   - `TeamCreatedEvent.java`
   - `MemberAddedToTeamEvent.java`
   - `TeamMemberRemovedEvent.java`

## Notes
- All listeners use the same consumer group (`collab-service-group`) for proper load balancing
- Events are processed transactionally to ensure data consistency
- The service handles both current and future event formats gracefully
- Comprehensive error handling ensures system resilience