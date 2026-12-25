-- Planners list only their own runs, so look them up by warehouse and owner.
CREATE INDEX simulation_run_owner_idx ON simulation_run (warehouse_id, created_by, id DESC);
