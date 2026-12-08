-- 게시글 수정 시각 (#3). 비어 있으면 한 번도 수정하지 않은 글
ALTER TABLE post ADD COLUMN updated_at TIMESTAMP(6) NULL;
