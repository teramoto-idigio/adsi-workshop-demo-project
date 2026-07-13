ALTER TABLE attendance_records ADD COLUMN work_type VARCHAR(50);
ALTER TABLE attendance_records ADD COLUMN memo VARCHAR(200);
ALTER TABLE attendance_records ADD COLUMN memo_updated_at TIMESTAMP WITH TIME ZONE;
ALTER TABLE attendance_records ADD COLUMN memo_updated_by UUID;
