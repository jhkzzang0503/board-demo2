import { FormEvent, useEffect, useState } from 'react';
import { ApiError, createPost, deletePost, listPosts, login, logout, me, NewPost, Post, updatePost, User } from './api';
import { formatDate } from './formatDate';
import Notices from './Notices';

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
  const [posts, setPosts] = useState<Post[]>([]);
  // search: 요청할 조건 · shown: 지금 화면의 목록이 어떤 조건의 결과인지 (null 이면 아직 못 받음)
  const [search, setSearch] = useState({ q: '', page: 0 });
  const [shown, setShown] = useState<{ q: string; page: number; totalPages: number } | null>(null);
  const [keyword, setKeyword] = useState('');
  const [open, setOpen] = useState<number | null>(null);
  const [error, setError] = useState('');
  const [form, setForm] = useState({ title: '', content: '' });
  // 수정 중인 글. 한 번에 하나만 고친다
  const [editing, setEditing] = useState<(NewPost & { id: number; error: string }) | null>(null);

  // 401 이면 세션이 끝난 것이므로 로그인 화면으로 돌아간다
  const fail = (e: ApiError) => (e.status === 401 ? onSignedOut() : setError(e.message));

  const load = () => setSearch((s) => ({ ...s }));
  useEffect(() => {
    // 늦게 도착한 이전 조건의 응답은 버린다
    let stale = false;
    listPosts(search.q, search.page).then((r) => {
      if (stale) return;
      // 마지막 글을 지워 페이지가 비면 남은 마지막 페이지로
      if (r.items.length === 0 && r.page > 0) {
        setSearch({ q: search.q, page: Math.max(r.totalPages - 1, 0) });
        return;
      }
      setPosts(r.items);
      setShown({ q: search.q, page: r.page, totalPages: r.totalPages });
    }).catch((e: ApiError) => { if (!stale) fail(e); });
    return () => { stale = true; };
  }, [search]);

  const goTo = (q: string, page: number) => {
    setError('');
    setSearch({ q, page });
  };

  const find = (e: FormEvent) => {
    e.preventDefault();
    goTo(keyword.trim(), 0);
  };

  const submit = async (e: FormEvent) => {
    e.preventDefault();
    setError('');
    try {
      await createPost(form);
      setForm({ title: '', content: '' });
      // 새 글이 보이도록 검색을 풀고 첫 페이지로
      setKeyword('');
      setSearch({ q: '', page: 0 });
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
    setEditing({ id, title, content, error: '' });
    try {
      await updatePost(id, { title, content });
      setEditing(null);
      load();
    } catch (err) {
      const failed = err as ApiError;
      // 실패해도 입력한 내용은 남기고, 사유는 수정 칸에 보인다
      if (failed.status === 401) onSignedOut();
      else setEditing({ id, title, content, error: failed.message });
    }
  };

  const signOut = () => logout().then(onSignedOut).catch(fail);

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

      <form onSubmit={find} className="search" role="search">
        <input aria-label="검색어" placeholder="제목 · 본문 · 작성자 검색" maxLength={100} value={keyword} onChange={(e) => setKeyword(e.target.value)} />
        <button type="submit">검색</button>
        {search.q && <button type="button" onClick={() => { setKeyword(''); goTo('', 0); }}>전체 보기</button>}
      </form>

      <Notices isAdmin={user.role === 'ADMIN'} onSignedOut={onSignedOut} />


      {shown?.totalPages === 0 && <p className="empty">{shown.q ? '검색 결과가 없습니다' : '게시글이 없습니다'}</p>}

      <ul className="list">
        {posts.map((p) => (
          <li key={p.id} className="card">
            <button className="title" onClick={() => setOpen(open === p.id ? null : p.id)}>{p.title}</button>
            <span className="meta">
              <span title={formatDate(p.createdAt).full}>{p.author} · {formatDate(p.createdAt).short}</span>
              {p.updatedAt && <span title={formatDate(p.updatedAt).full}> · 수정됨 {formatDate(p.updatedAt).short}</span>}
            </span>
            {open === p.id && editing?.id !== p.id && (
              <div className="body">
                <p>{p.content}</p>
                {p.authorId === user.id && (
                  <div className="actions">
                    <button className="ghost edit" onClick={() => setEditing({ id: p.id, title: p.title, content: p.content, error: '' })}>수정</button>
                    <button className="ghost" onClick={() => remove(p.id)}>삭제</button>
                  </div>
                )}
              </div>
            )}
            {open === p.id && editing?.id === p.id && (
              <form onSubmit={save} className="edit-form">
                <input aria-label="수정 제목" maxLength={255} value={editing.title} onChange={(e) => setEditing({ ...editing, title: e.target.value })} />
                <textarea aria-label="수정 내용" rows={6} maxLength={4000} value={editing.content} onChange={(e) => setEditing({ ...editing, content: e.target.value })} />
                <div className="actions">
                  <button type="submit">저장</button>
                  <button type="button" className="ghost edit" onClick={() => setEditing(null)}>취소</button>
                </div>
                {editing.error && <p className="error">{editing.error}</p>}
              </form>
            )}
          </li>
        ))}
      </ul>

      {shown && shown.totalPages > 1 && (
        <nav className="pager" aria-label="페이지">
          <button type="button" disabled={shown.page === 0} onClick={() => goTo(shown.q, shown.page - 1)}>이전</button>
          <span>{shown.page + 1} / {shown.totalPages}</span>
          <button type="button" disabled={shown.page + 1 >= shown.totalPages} onClick={() => goTo(shown.q, shown.page + 1)}>다음</button>
        </nav>
      )}
    </>
  );
}
