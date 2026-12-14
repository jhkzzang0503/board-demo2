import { FormEvent, useState } from 'react';
import { ApiError, Post, updatePost } from './api';

type Props = { post: Post; onSaved: () => void; onCancel: () => void; onSignedOut: () => void };

export default function EditPostForm({ post, onSaved, onCancel, onSignedOut }: Props) {
  const [form, setForm] = useState({ title: post.title, content: post.content });
  const [error, setError] = useState('');

  const submit = async (e: FormEvent) => {
    e.preventDefault();
    setError('');
    try {
      await updatePost(post.id, form);
      onSaved();
    } catch (err) {
      const failed = err as ApiError;
      if (failed.status === 401) onSignedOut();
      else setError(failed.message);
    }
  };

  return (
    <form onSubmit={submit} className="card">
      <input aria-label="제목" maxLength={255} value={form.title} onChange={(e) => setForm({ ...form, title: e.target.value })} />
      <textarea aria-label="내용" rows={3} maxLength={4000} value={form.content} onChange={(e) => setForm({ ...form, content: e.target.value })} />
      <button type="submit">저장</button>
      <button type="button" className="ghost" onClick={onCancel}>취소</button>
      {error && <p className="error">{error}</p>}
    </form>
  );
}
