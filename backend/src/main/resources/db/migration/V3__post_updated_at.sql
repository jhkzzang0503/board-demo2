-- 글 수정 시각 (#3). 수정한 적이 없으면 NULL
ALTER TABLE post ADD COLUMN updated_at TIMESTAMP(6) NULL;
