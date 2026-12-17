-- USER remains a supported employee alias for older clients and existing accounts.
ALTER TABLE users DROP CONSTRAINT users_role_check;
ALTER TABLE users ADD CONSTRAINT users_role_check CHECK (role IN ('USER','EMPLOYEE','HR','ADMIN'));

CREATE TABLE departments (id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY, name varchar(100) NOT NULL);
CREATE TABLE designations (id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY, name varchar(100) NOT NULL);
CREATE UNIQUE INDEX department_name ON departments(lower(name));
CREATE UNIQUE INDEX designation_name ON designations(lower(name));

ALTER TABLE users
 ADD COLUMN department_id bigint REFERENCES departments,
 ADD COLUMN designation_id bigint REFERENCES designations,
 ADD COLUMN manager_id bigint REFERENCES users ON DELETE SET NULL CHECK (manager_id <> id),
 ADD COLUMN phone varchar(32) NOT NULL DEFAULT '',
 ADD COLUMN address varchar(250) NOT NULL DEFAULT '',
 ADD COLUMN joined_on date,
 ADD COLUMN ended_on date,
 ADD COLUMN leave_days int NOT NULL DEFAULT 20 CHECK (leave_days BETWEEN 0 AND 3650);

CREATE TABLE role_permissions (
 role varchar(10) NOT NULL CHECK (role IN ('EMPLOYEE','HR')),
 permission text NOT NULL,
 enabled boolean NOT NULL DEFAULT true,
 PRIMARY KEY(role,permission)
);
INSERT INTO role_permissions(role,permission) VALUES
 ('EMPLOYEE','clock'),('EMPLOYEE','apply'),('EMPLOYEE','profile'),
 ('HR','people'),('HR','organization'),('HR','time'),('HR','review'),('HR','reports');

CREATE TABLE attendance (
 id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
 user_id bigint REFERENCES users ON DELETE SET NULL,
 work_day date NOT NULL,
 started timestamptz NOT NULL,
 finished timestamptz,
 CHECK (work_day = (started AT TIME ZONE 'UTC')::date),
 CHECK (finished > started),
 UNIQUE(user_id,work_day)
);
CREATE UNIQUE INDEX one_open_shift ON attendance(user_id) WHERE finished IS NULL;
CREATE INDEX work_date ON attendance(work_day DESC);

CREATE TABLE leave_requests (
 id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
 user_id bigint REFERENCES users ON DELETE SET NULL,
 first_day date NOT NULL,
 last_day date NOT NULL CHECK (last_day >= first_day),
 days int GENERATED ALWAYS AS (last_day-first_day+1) STORED,
 reason varchar(500) NOT NULL,
 state text NOT NULL DEFAULT 'PENDING' CHECK (state IN ('PENDING','APPROVED','REJECTED')),
 reviewer bigint REFERENCES users ON DELETE SET NULL,
 reviewed_at timestamptz,
 created_at timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX leave_by_person ON leave_requests(user_id,state);

-- History survives logout and account deletion. Never copy credentials or tokens.
CREATE TABLE access_events (
 id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
 user_id bigint NOT NULL,
 event text NOT NULL,
 occurred_at timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX access_by_person ON access_events(user_id,id DESC);
CREATE TABLE audit_log (
 id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
 actor_id bigint NOT NULL,
 action text NOT NULL,
 detail text NOT NULL,
 occurred_at timestamptz NOT NULL DEFAULT now()
);

CREATE FUNCTION record_session_event() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
 IF TG_OP = 'INSERT' THEN
   INSERT INTO access_events(user_id,event) VALUES (NEW.user_id,'Login');
 ELSE
   INSERT INTO access_events(user_id,event) VALUES (OLD.user_id,
     CASE WHEN OLD.expires_at <= now() THEN 'Expired'
          WHEN current_setting('nexora.logout',true) = 'yes' THEN 'Logout'
          ELSE 'Revoked' END);
 END IF;
 RETURN NULL;
END $$;
CREATE TRIGGER session_event AFTER INSERT OR DELETE ON login_sessions
 FOR EACH ROW EXECUTE FUNCTION record_session_event();

CREATE FUNCTION revoke_on_account_change() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
 DELETE FROM login_sessions WHERE user_id=NEW.id;
 RETURN NULL;
END $$;
CREATE TRIGGER revoke_access AFTER UPDATE ON users FOR EACH ROW
 WHEN (OLD.role <> NEW.role OR OLD.status <> NEW.status OR OLD.password_hash <> NEW.password_hash)
 EXECUTE FUNCTION revoke_on_account_change();

DO $$
BEGIN
 IF EXISTS (SELECT FROM pg_roles WHERE rolname='nexora_user') THEN
   REVOKE UPDATE,DELETE ON audit_log,access_events FROM nexora_user;
   REVOKE ALL ON flyway_schema_history FROM nexora_user;
 END IF;
END $$;
