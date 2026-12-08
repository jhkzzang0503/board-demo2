import { FormEvent, useEffect, useState } from 'react';
import { ApiError, call, User } from './api';
import { formatDate } from './formatDate';

type Notice = { id: number; title: string; content: string; author: string; pinned: boolean; createdAt: string };

const emptyForm = { title: '', content: '', pinned: true };

/**
 * 게시글 목록 위의 공지 영역. 게시글 목록 API 와 따로 불러온다.
 * 목록의 검색어 · 페이지(0부터)는 window 의 'board:list-query' 이벤트로 받는다.
 */
export default function Notices({ user, onSignedOut }: { user: User; onSignedOut: () => void }) {
  const [query, setQuery] = useState({ q: '', page: 0 });
  const [version, setVersion] = useState(0); // 작성 · 고정 뒤 다시 불러오기
  const [notices, setNotices] = useState<Notice[]>([]);
  const [open, setOpen] = useState<number | null>(null);
  const [form, setForm] = useState(emptyForm);
  const [error, setError] = useState('');
  const admin = user.role === 'ADMIN';

  const fail = (e: ApiError) => (e.status === 401 ? onSignedOut() : setError(e.message));

  const load = () => setVersion((v) => v + 1);

  useEffect(() => {
    const onQuery = (e: Event) => setQuery((e as CustomEvent<{ q: string; page: number }>).detail);
    window.addEventListener('board:list-query', onQuery);
    return () => window.removeEventListener('board:list-query', onQuery);
  }, []);

  useEffect(() => {
    // 검색어가 바뀐 뒤 늦게 온 이전 응답은 버린다
    let stale = false;
    call<Notice[]>(`/api/notices?q=${encodeURIComponent(query.q)}`)
      .then((list) => { if (!stale) setNotices(list); })
      .catch((e: ApiError) => { if (!stale) fail(e); });
    return () => { stale = true; };
  }, [query.q, version]);

  const submit = async (e: FormEvent) => {
    e.preventDefault();
    setError('');
    try {
      await call<Notice>('/api/notices', { method: 'POST', body: JSON.stringify(form) });
      setForm(emptyForm);
      load();
    } catch (err) {
      fail(err as ApiError);
    }
  };

  const pin = async (id: number, pinned: boolean) => {
    setError('');
    await call<Notice>(`/api/notices/${id}/pin`, { method: 'PUT', body: JSON.stringify({ pinned }) }).catch(fail);
    load();
  };

  return (
    <>
      {admin && (
        <form onSubmit={submit} className="card">
          <input placeholder="공지 제목" maxLength={255} value={form.title} onChange={(e) => setForm({ ...form, title: e.target.value })} />
          <textarea placeholder="공지 내용" rows={3} maxLength={4000} value={form.content} onChange={(e) => setForm({ ...form, content: e.target.value })} />
          <label><input type="checkbox" checked={form.pinned} onChange={(e) => setForm({ ...form, pinned: e.target.checked })} /> 상단 고정</label>
          <button type="submit">공지 등록</button>
        </form>
      )}
      {error && <p className="error">{error}</p>}

      <ul className="list">
        {query.page === 0 && notices.map((n) => (
          <li key={n.id} className="card notice">
            <button className="title" onClick={() => setOpen(open === n.id ? null : n.id)}>
              [{n.pinned ? '공지' : '고정 해제'}] {n.title}
            </button>
            <span className="meta" title={formatDate(n.createdAt).full}>{n.author} · {formatDate(n.createdAt).short}</span>
            {open === n.id && (
              <div className="body">
                <p>{n.content}</p>
              </div>
            )}
            {admin && <button className="ghost" onClick={() => pin(n.id, !n.pinned)}>{n.pinned ? '고정 해제' : '고정'}</button>}
          </li>
        ))}
      </ul>
    </>
  );
}
