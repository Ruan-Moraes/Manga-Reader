-- A fixed initial value backfills existing accounts. The JWT subject binds
-- each signed generation to one user, and revocations replace it with a UUID.
ALTER TABLE users
    ADD COLUMN access_token_generation UUID NOT NULL
        DEFAULT '00000000-0000-0000-0000-000000000000';
