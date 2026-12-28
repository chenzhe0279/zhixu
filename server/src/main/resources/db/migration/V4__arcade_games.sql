-- V3 created one unnamed CHECK per column. Identify the game check explicitly
-- by its column so existing score constraints and account records stay intact.
ALTER TABLE arcade_best
    DROP CHECK arcade_best_chk_1,
    ADD CONSTRAINT chk_arcade_game CHECK (game IN ('orbit','memory','merge','snake','mines','stack','breakout','blocks'));
