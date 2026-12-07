import { FormEvent, useEffect, useState } from 'react';
import { ApiError, createPost, deletePost, listPosts, login, logout, me, PostPage, updatePost, User } from './api';
import { formatDate } from './formatDate';

export default function App() {
  // undefined: 로그인 여부 확인 중 · null: 비로그인
  const [user, setUser] = useState<User | null | undefined>(undefined);
  const [error, setError] = useState('');

  useEffect(() => {
    me().then(setUser).catch((e: ApiError) => {
      setUser(null);
      if (e.status !== 401) setError(e.message);
    });
  }, []);

  return (
    <main>
      <h1>게시판</h1>
      {user === null && <Login initialError={error} onLogin={(u) => { setError(''); setUser(u); }} />}
      {user && <Board key={user.id} user={user} onSignedOut={() => setUser(null)} />}
    </main>
  );
}

function Login({ initialError, onLogin }: { initialError: string; onLogin: (user: User) => void }) {
  const [loginId, setLoginId] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState(initialError);

  const submit = async (e: FormEvent) => {
    e.preventDefault();
    setError('');
    try {
      onLogin(await login(loginId, password));
    } catch (err) {
      setPassword('');
      setError((err as Error).message);
    }
  };

  return (
    <form onSubmit={submit} className="card">
      <input placeholder="아이디" autoComplete="username" maxLength={30} value={loginId} onChange={(e) => setLoginId(e.target.value)} />
      <input type="password" placeholder="비밀번호" autoComplete="current-password" maxLength={72} value={password} onChange={(e) => setPassword(e.target.value)} />
      <button type="submit">로그인</button>
      {error && <p className="error">{error}</p>}
    </form>
  );
}

function Board({ user, onSignedOut }: { user: User; onSignedOut: () => void }) {
  // null: 아직 못 받음
  const [result, setResult] = useState<PostPage | null>(null);
  // 지금 보는 목록의 검색어 · 페이지. 값이 바뀔 때마다 다시 조회한다
  const [view, setView] = useState({ q: '', page: 0 });
  const [keyword, setKeyword] = useState('');
  const [open, setOpen] = useState<number | null>(null);
  const [error, setError] = useState('');
  const [form, setForm] = useState({ title: '', content: '' });
  const [editing, setEditing] = useState<{ id: number; title: string; content: string; error: string } | null>(null);

  // 401 이면 세션이 끝난 것이므로 로그인 화면으로 돌아간다
  const fail = (e: ApiError) => (e.status === 401 ? onSignedOut() : setError(e.message));

  const load = () => setView((v) => ({ ...v }));
  useEffect(() => {
    // 늦게 온 이전 요청의 응답은 버린다
    let stale = false;
    listPosts(view.q, view.page)
      .then((r) => {
        if (stale) return;
        // 마지막 글을 지워 페이지가 없어지면 마지막 페이지로 간다
        if (r.page > 0 && r.page >= r.totalPages) setView({ q: view.q, page: Math.max(r.totalPages - 1, 0) });
        else setResult(r);
      })
      .catch((e: ApiError) => { if (!stale) fail(e); });
    return () => { stale = true; };
  }, [view]);

  const search = (e: FormEvent) => {
    e.preventDefault();
    setError('');
    setView({ q: keyword.trim(), page: 0 });
  };

  const showAll = () => {
    setKeyword('');
    setView({ q: '', page: 0 });
  };

  const submit = async (e: FormEvent) => {
    e.preventDefault();
    setError('');
    try {
      await createPost(form);
      setForm({ title: '', content: '' });
      // 새 글이 보이도록 전체 목록의 첫 페이지로
      showAll();
    } catch (err) {
      fail(err as ApiError);
    }
  };

  const remove = async (id: number) => {
    setError('');
    await deletePost(id).catch(fail);
    load();
  };

  const save = async (e: FormEvent) => {
    e.preventDefault();
    if (!editing) return;
    const { id, title, content } = editing;
    setEditing({ ...editing, error: '' });
    try {
      await updatePost(id, { title, content });
      setEditing((cur) => (cur?.id === id ? null : cur));
      load();
    } catch (err) {
      const failure = err as ApiError;
      if (failure.status === 401) onSignedOut();
      else setEditing((cur) => (cur?.id === id ? { ...cur, error: failure.message } : cur));
    }
  };

  const signOut =() => logout().then(onSignedOut).catch(fail);

  return (
    <>
      <div className="user">
        <span>{user.displayName}</span>
        <button type="button" onClick={signOut}>로그아웃</button>
      </div>

      <form onSubmit={submit} className="card">
        <input placeholder="제목" maxLength={255} value={form.title} onChange={(e) => setForm({ ...form, title: e.target.value })} />
        <textarea placeholder="내용" rows={3} maxLength={4000} value={form.content} onChange={(e) => setForm({ ...form, content: e.target.value })} />
        <button type="submit">글쓰기</button>
        {error && <p className="error">{error}</p>}
      </form>

      <form onSubmit={search} className="search" role="search">
        <input type="search" aria-label="검색어" placeholder="제목 · 본문 · 작성자 검색" maxLength={100} value={keyword} onChange={(e) => setKeyword(e.target.value)} />
        <button type="submit">검색</button>
        {view.q && <button type="button" onClick={showAll}>전체 보기</button>}
      </form>

      {result?.totalElements === 0 && <p className="empty">{view.q ? '검색 결과가 없습니다' : '게시글이 없습니다'}</p>}

      <ul className="list">
        {result?.items.map((p) => (
          <li key={p.id} className="card">
            <button className="title" onClick={() => setOpen(open === p.id ? null : p.id)}>{p.title}</button>
            <span className="meta" title={formatDate(p.createdAt).full}>{p.author} · {formatDate(p.createdAt).short}</span>
            {open === p.id && (
              <div className="body">
                {editing?.id === p.id ? (
                  <form onSubmit={save} className="edit">
                    <input aria-label="제목 수정" maxLength={255} value={editing.title} onChange={(e) => setEditing({ ...editing, title: e.target.value })} />
                    <textarea aria-label="내용 수정" rows={5} maxLength={4000} value={editing.content} onChange={(e) => setEditing({ ...editing, content: e.target.value })} />
                    <div className="actions">
                      <button type="submit">저장</button>
                      <button type="button" className="ghost" onClick={() => setEditing(null)}>취소</button>
                    </div>
                    {editing.error && <p className="error">{editing.error}</p>}
                  </form>
                ) : (
                  <>
                    <p>{p.content}</p>
                    {p.updatedAt && <span className="meta">수정됨 · {formatDate(p.updatedAt).full}</span>}
                    {p.authorId === user.id && (
                      <div className="actions">
                        <button className="ghost" onClick={() => setEditing({ id: p.id, title: p.title, content: p.content, error: '' })}>수정</button>
                        <button className="ghost" onClick={() => remove(p.id)}>삭제</button>
                      </div>
                    )}
                  </>
                )}
              </div>
            )}
          </li>
        ))}
      </ul>

      {result && result.totalPages > 1 && (
        <nav className="pager" aria-label="페이지">
          <button type="button" disabled={result.page === 0} onClick={() => setView({ q: view.q, page: result.page - 1 })}>이전</button>
          <span>{result.page + 1} / {result.totalPages}</span>
          <button type="button" disabled={result.page + 1 >= result.totalPages} onClick={() => setView({ q: view.q, page: result.page + 1 })}>다음</button>
        </nav>
      )}
    </>
  );
}
