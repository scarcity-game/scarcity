-- How many times in a row the answers to this turn were refused for one reason, and that reason with its numbers
-- masked (docs/actions.md, "Intelligence services"; #1615). A service that failed in between changes neither.
ALTER TABLE turn_outbox
    ADD COLUMN refusals    integer NOT NULL DEFAULT 0,
    ADD COLUMN refused_for text;
