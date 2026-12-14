import { FormEvent, useEffect, useState } from 'react';
import { ApiError, createNotice, listNotices, Notice, pinNotice, User } from './api';
import { formatDate } from './formatDate';

/** 목록 위 공지 영역. 작성 · 고정 해제는 관리자에게만 보인다 (권한 확인은 서버가 한다). */
export default function Notices({ user, onSignedOut }: { user: User; onSignedOut: () => void }) {
  const [notices, setNotices] = useState<Notice[]>([]);
  const [open, setOpen] = useState<number | null>(null);
  const [error, setError] = useState('');
  const [form, setForm] = useState({ title: '', content: '' });
  const admin = user.role === 'ADMIN';

  const fail = (e: ApiError) => (e.status === 401 ? onSignedOut() : setError(e.message));

  const load = () => listNotices().then(setNotices).catch(fail);
  useEffect(() => { load(); }, []);

  const submit = async (e: FormEvent) => {
    e.preventDefault();
    setError('');
    try {
      await createNotice({ ...form, pinned: true });
      setForm({ title: '', content: '' });
      load();
    } catch (err) {
      fail(err as ApiError);
    }
  };

  const unpin = async (id: number) => {
    setError('');
    await pinNotice(id, false).catch(fail);
    load();
  };

  return (
    <section aria-label="공지">
      {admin && (
        <form onSubmit={submit} className="card">
          <input placeholder="공지 제목" maxLength={255} value={form.title} onChange={(e) => setForm({ ...form, title: e.target.value })} />
          <textarea placeholder="공지 내용" rows={2} maxLength={4000} value={form.content} onChange={(e) => setForm({ ...form, content: e.target.value })} />
          <button type="submit">공지 등록(상단 고정)</button>
        </form>
      )}
      {error && <p className="error">{error}</p>}
      <ul className="list">
        {notices.map((n) => (
          <li key={n.id} className="card notice">
            <button className="title" onClick={() => setOpen(open === n.id ? null : n.id)}>[공지] {n.title}</button>
            <span className="meta" title={formatDate(n.createdAt).full}>{n.author} · {formatDate(n.createdAt).short}</span>
            {open === n.id && (
              <div className="body">
                <p>{n.content}</p>
                {admin && <button className="ghost" onClick={() => unpin(n.id)}>고정 해제</button>}
              </div>
            )}
          </li>
        ))}
      </ul>
    </section>
  );
}
