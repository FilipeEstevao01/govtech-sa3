CREATE EXTENSION IF NOT EXISTS pgcrypto;
CREATE ROLE govapp LOGIN;
-- Password is assigned by the initialization shell script.
CREATE TABLE document(id text PRIMARY KEY, agency text NOT NULL, owner text NOT NULL, description text NOT NULL);
CREATE TABLE audit_event(seq bigint PRIMARY KEY, occurred_at timestamptz NOT NULL, actor text NOT NULL, operation text NOT NULL, origin text NOT NULL, outcome text NOT NULL, previous_hash text NOT NULL, hash text NOT NULL);
CREATE FUNCTION chain_audit() RETURNS trigger LANGUAGE plpgsql SECURITY DEFINER SET search_path=public,pg_temp AS $$
BEGIN
  PERFORM pg_advisory_xact_lock(4444);
  SELECT seq+1, hash INTO NEW.seq, NEW.previous_hash FROM audit_event ORDER BY seq DESC LIMIT 1;
  NEW.seq := COALESCE(NEW.seq,1); NEW.previous_hash := COALESCE(NEW.previous_hash,'GENESIS');
  NEW.occurred_at := clock_timestamp();
  NEW.hash := encode(digest(convert_to(jsonb_build_array(NEW.seq,extract(epoch from NEW.occurred_at),NEW.actor,NEW.operation,NEW.origin,NEW.outcome,NEW.previous_hash)::text,'UTF8'),'sha256'),'hex');
  RETURN NEW;
END $$;
CREATE TRIGGER audit_chain BEFORE INSERT ON audit_event FOR EACH ROW EXECUTE FUNCTION chain_audit();
CREATE FUNCTION deny_mutation() RETURNS trigger LANGUAGE plpgsql AS $$ BEGIN RAISE EXCEPTION 'Audit is append-only'; END $$;
CREATE TRIGGER audit_no_change BEFORE UPDATE OR DELETE OR TRUNCATE ON audit_event FOR EACH STATEMENT EXECUTE FUNCTION deny_mutation();
GRANT CONNECT ON DATABASE govtech TO govapp;
GRANT SELECT,INSERT ON document TO govapp;
GRANT SELECT ON audit_event TO govapp;
GRANT INSERT(actor,operation,origin,outcome) ON audit_event TO govapp;

REVOKE CREATE ON SCHEMA public FROM PUBLIC;
