-- 수정 시각. 비어 있으면 수정한 적 없는 글
ALTER TABLE post ADD COLUMN updated_at TIMESTAMP(6) NULL;
