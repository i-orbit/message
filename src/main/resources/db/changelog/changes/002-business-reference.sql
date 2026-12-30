--liquibase formatted sql
--changeset orbit:002-message-business-reference
ALTER TABLE message ADD (source VARCHAR(64), business_type VARCHAR(64), business_id VARCHAR(128));
--rollback ALTER TABLE message DROP COLUMN business_id, DROP COLUMN business_type, DROP COLUMN source;

--changeset orbit:002-tenant-welcome-reference
UPDATE message SET source = 'iam', business_type = 'TENANT', business_id = tenant_id
WHERE business = 'TENANT_WELCOME' AND tenant_id IS NOT NULL AND source IS NULL AND business_type IS NULL AND business_id IS NULL;
--rollback UPDATE message SET source = NULL, business_type = NULL, business_id = NULL WHERE business = 'TENANT_WELCOME' AND source = 'iam' AND business_type = 'TENANT' AND business_id = tenant_id;
