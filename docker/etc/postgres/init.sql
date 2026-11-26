-- --------------------------------------------
-- CREATE dev-system database
-- --------------------------------------------

CREATE DATABASE "system" WITH OWNER = pg_database_owner ENCODING = 'UTF8' LC_COLLATE = 'en_US.utf8' LC_CTYPE = 'en_US.utf8' TABLESPACE = pg_default CONNECTION LIMIT = -1;
CREATE DATABASE "api-gateway" WITH OWNER = pg_database_owner ENCODING = 'UTF8' LC_COLLATE = 'en_US.utf8' LC_CTYPE = 'en_US.utf8' TABLESPACE = pg_default CONNECTION LIMIT = -1;
CREATE DATABASE "smart-asset" WITH OWNER = pg_database_owner ENCODING = 'UTF8' LC_COLLATE = 'en_US.utf8' LC_CTYPE = 'en_US.utf8' TABLESPACE = pg_default CONNECTION LIMIT = -1;
-- wini-work(서비스 코드명 w-jira) - 이 파일은 postgres_data가 비어 있을 때(최초 기동)만 실행된다.
-- 이미 기동 중인 기존 DB에는 아래 문장을 psql로 한 번 직접 실행해야 한다.
CREATE DATABASE "w-jira" WITH OWNER = pg_database_owner ENCODING = 'UTF8' LC_COLLATE = 'en_US.utf8' LC_CTYPE = 'en_US.utf8' TABLESPACE = pg_default CONNECTION LIMIT = -1;