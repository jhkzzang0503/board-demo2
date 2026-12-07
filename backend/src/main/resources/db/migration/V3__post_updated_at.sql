-- 게시글 수정 시각. 수정한 적이 없는 글(기존 글 포함)은 NULL
ALTER TABLE post ADD COLUMN updated_at TIMESTAMP(6) NULL;
