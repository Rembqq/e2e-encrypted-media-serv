-- A blob reference is created by backup_files, not by the preliminary upload.
-- This also repairs counts created before that rule was enforced.
UPDATE blobs b
SET refcount = (
    SELECT COUNT(*)
    FROM backup_files bf
    WHERE bf.blob_id = b.id
);
