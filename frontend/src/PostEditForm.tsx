import { FormEvent, useState } from 'react';
import { ApiError, Post, updatePost } from './api';

/** 작성자 글 수정. 「수정」 버튼을 누르면 입력 칸이 열린다. */
export default function PostEditForm({ post, onSaved, onSignedOut }: {
  post: Post;
  onSaved: () => void;
  onSignedOut: () => void;
}) {
  const [form, setForm] = useState<{ title: string; content: string } | null>(null);
  const [error, setError] = useState('');

  if (!form) {
    return (
      <button type="button" className="edit-open" onClick={() => { setError(''); setForm({ title: post.title, content: post.content }); }}>
        수정
      </button>
    );
  }

  const save = async (e: FormEvent) => {
    e.preventDefault();
    setError('');
    try {
      await updatePost(post.id, form);
      setForm(null);
      onSaved();
    } catch (err) {
      const apiError = err as ApiError;
      if (apiError.status === 401) onSignedOut();
      else setError(apiError.message);
    }
  };

  return (
    <form onSubmit={save} className="edit">
      <input aria-label="제목" maxLength={255} value={form.title} onChange={(e) => setForm({ ...form, title: e.target.value })} />
      <textarea aria-label="내용" rows={3} maxLength={4000} value={form.content} onChange={(e) => setForm({ ...form, content: e.target.value })} />
      <div>
        <button type="submit">저장</button>{' '}
        <button type="button" onClick={() => setForm(null)}>취소</button>
      </div>
      {error && <p className="error">{error}</p>}
    </form>
  );
}
