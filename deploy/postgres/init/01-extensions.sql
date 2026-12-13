CREATE EXTENSION IF NOT EXISTS "uuid-ossp";
CREATE EXTENSION IF NOT EXISTS "pg_trgm";
COMMENT ON EXTENSION "uuid-ossp" IS 'UUID generation for primary keys';