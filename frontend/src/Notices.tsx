import { FormEvent, useEffect, useState } from 'react';
import { ApiError, createNotice, listNotices, Notice, pinNotice } from './api';
import { formatDate } from './formatDate';

const empty = { title: '', content: '', pinned: true };

type Props = {
  isAdmin: boolean;
  /** 목록의 검색어. 일치하는 공지만 보인다 */
  q?: string;
  /** 목록이 첫 페이지인지. 공지는 첫 페이지에만 보인다 */
  firstPage?: boolean;
  onSignedOut: () => void;
};

/** 목록 위 공지 영역. */
export default function Notices({ isAdmin, q = '', firstPage = true, onSignedOut }: Props) {
  const [notices, setNotices] = useState<Notice[]>([]);
  const [open, setOpen] = useState<number | null>(null);
  const [error, setError] = useState('');
  const [form, setForm] = useState(empty);
  // 쓰기 · 고정 뒤에 다시 읽기 위한 값
  const [version, setVersion] = useState(0);

  const fail = (e: ApiError) => (e.status === 401 ? onSignedOut() : setError(e.message));

  useEffect(() => {
    // 검색어가 빨리 바뀌면 늦게 온 이전 응답은 버린다
    let stale = false;
    listNotices(q)
      .then((list) => { if (!stale) setNotices(list); })
      .catch((e: ApiError) => { if (!stale) fail(e); });
    return () => { stale = true; };
  }, [q, version]);

  const change = async (request: () => Promise<unknown>) => {
    setError('');
    try {
      await request();
      setVersion((v) => v + 1);
    } catch (err) {
      fail(err as ApiError);
    }
  };

  const submit = (e: FormEvent) => {
    e.preventDefault();
    change(async () => {
      await createNotice(form);
      setForm(empty);
    });
  };

  if (!firstPage) return null;

  return (
    <section aria-label="공지">
      {isAdmin && (
        <details className="card">
          <summary>공지 쓰기</summary>
          <form onSubmit={submit} className="notice-form">
            <input placeholder="공지 제목" maxLength={255} value={form.title} onChange={(e) => setForm({ ...form, title: e.target.value })} />
            <textarea placeholder="공지 내용" rows={3} maxLength={4000} value={form.content} onChange={(e) => setForm({ ...form, content: e.target.value })} />
            <label><input type="checkbox" checked={form.pinned} onChange={(e) => setForm({ ...form, pinned: e.target.checked })} /> 상단에 고정</label>
            <button type="submit">공지 등록</button>
          </form>
        </details>
      )}
      {error && <p className="error">{error}</p>}
      <ul className="list">
        {notices.map((n) => (
          <li key={n.id} className="card notice">
            <span className="badge">{n.pinned ? '공지' : '고정 안 함'}</span>
            <button className="title" onClick={() => setOpen(open === n.id ? null : n.id)}>{n.title}</button>
            <span className="meta" title={formatDate(n.createdAt).full}>{n.author} · {formatDate(n.createdAt).short}</span>
            {open === n.id && <div className="body"><p>{n.content}</p></div>}
            {isAdmin && (
              <button className="ghost pin" onClick={() => change(() => pinNotice(n.id, !n.pinned))}>
                {n.pinned ? '고정 해제' : '고정'}
              </button>
            )}
          </li>
        ))}
      </ul>
    </section>
  );
}
