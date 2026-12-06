--liquibase formatted sql

--changeset rachel:018-add-household-planning-rules
ALTER TABLE household ADD COLUMN planning_rules TEXT;
