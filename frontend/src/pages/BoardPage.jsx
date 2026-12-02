import { Fragment, useCallback, useEffect, useRef, useState } from "react";
import { useLocation, useNavigate } from "react-router-dom";
import Modal from "../components/Modal.jsx";
import Pagination from "../components/Pagination.jsx";
import { useAuth } from "../context/AuthContext.jsx";
import * as api from "../api/index.js";
import { errorMessage, storage } from "../api/client.js";
import { shortDate } from "../utils/format.js";

/** 게시판: 비회원은 읽기만, 회원은 글쓰기·댓글·추천 (서버에서도 막음) */
export default function BoardPage() {
  const { user, openAuth } = useAuth();
  const [filter, setFilter] = useState("all");
  const [page, setPage] = useState(0);        // 지금 페이지 (0부터)
  const [list, setList] = useState({ content: [], totalPages: 0, totalElements: 0 });
  const [listError, setListError] = useState("");
  const [openId, setOpenId] = useState(null);
  const [writing, setWriting] = useState(false);
  // 탐색하기에서 "글로 쓰기"를 눌러 넘어온 AI 추천 초안 (등록 전까지만 들고 있음)
  const [draft, setDraft] = useState(null);
  const location = useLocation();
  const navigate = useNavigate();

  // 넘어온 초안을 꺼내고 주소의 state는 비움 (새로고침·뒤로가기 때 다시 열리지 않게)
  useEffect(() => {
    const d = location.state?.draft;
    if (!d) return;
    setDraft(d);
    navigate(location.pathname, { replace: true, state: null });
  }, [location.state, location.pathname, navigate]);

  // 초안이 있으면: 로그인 상태면 글쓰기 창을 열고, 아니면 로그인부터 (로그인하면 이어서 열림)
  useEffect(() => {
    if (!draft) return;
    if (user) setWriting(true);
    else if (!storage.get("token")) openAuth("login"); // 토큰이 있으면 로그인 확인 중이니 기다림
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [draft, user]);

  const closeWriting = () => {
    setWriting(false);
    setDraft(null);
  };

  const loadPosts = useCallback(() => {
    api.fetchPosts(filter, page)
      .then((p) => {
        // 마지막 페이지의 글을 지워서 페이지가 비면 한 페이지 앞으로
        if (p.content.length === 0 && page > 0) {
          setPage(Math.max(0, p.totalPages - 1));
          return;
        }
        setList(p);
        setListError("");
      })
      .catch((e) => setListError(errorMessage(e, "글 목록을 불러오지 못했어요.")));
  }, [filter, page]);

  const changeFilter = (f) => {
    setFilter(f);
    setPage(0);
    setOpenId(null);
  };

  const changePage = (p) => {
    setPage(p);
    setOpenId(null);
  };

  const detailProps = {
    id: openId,
    onClose: () => setOpenId(null),
    onChanged: loadPosts,
    onDeleted: () => {
      setOpenId(null);
      loadPosts();
    },
  };

  useEffect(loadPosts, [loadPosts]);

  const startWriting = () => (user ? setWriting(true) : openAuth("login"));

  return (
    <section>
      <h1>내가 찾은 조합</h1>
      <p className="lead">직접 발견한 꿀조합을 공유하는 곳이에요. 추천 3개를 받으면 개념글로 올라가요.</p>

      {draft && !user && (
        <div className="notice">
          <span>AI 추천 「{draft.title}」으로 글을 쓰려면 로그인하세요. 로그인하면 내용이 채워진 글쓰기 창이 열려요.</span>
          <div className="row">
            <button className="btn small" type="button" onClick={() => openAuth("login")}>로그인</button>
            <button className="btn ghost small" type="button" onClick={() => setDraft(null)}>취소</button>
          </div>
        </div>
      )}

      {!user && (
        <div className="notice">
          <span>비회원은 글을 읽을 수만 있어요. 글쓰기, 댓글, 추천은 회원가입 후 이용할 수 있어요.</span>
          <button className="btn small" type="button" onClick={() => openAuth("signup")}>회원가입</button>
        </div>
      )}

      <div className="row between" style={{ marginBottom: 12 }}>
        <div className="seg" role="group" aria-label="글 목록">
          <button type="button" aria-pressed={filter === "all"} onClick={() => changeFilter("all")}>전체글</button>
          <button type="button" aria-pressed={filter === "best"} onClick={() => changeFilter("best")}>개념글</button>
        </div>
        <button className="btn small" type="button" onClick={startWriting}>{user ? "글쓰기" : "로그인하고 글쓰기"}</button>
      </div>

      {listError && <p className="err">{listError}</p>}
      <div className="table-wrap">
        <table>
          <thead>
            <tr><th style={{ width: 60 }}>번호</th><th>제목</th><th style={{ width: 120 }}>글쓴이</th><th style={{ width: 64 }}>추천</th><th style={{ width: 80 }}>날짜</th></tr>
          </thead>
          <tbody>
            {list.content.length === 0 && (
              <tr><td colSpan={5} className="muted">{filter === "best" ? "아직 개념글이 없어요. 추천 3개를 받으면 여기로 올라와요." : "아직 글이 없어요."}</td></tr>
            )}
            {list.content.map((p) => (
              <Fragment key={p.id}>
                <tr className={openId === p.id ? "open-row" : undefined}>
                  <td className="num">{p.id}</td>
                  <td className="title">
                    {/* 제목을 누르면 바로 아래에 내용이 펼쳐지고, 한 번 더 누르면 접힘 */}
                    <button type="button" aria-expanded={openId === p.id} onClick={() => setOpenId(openId === p.id ? null : p.id)}>
                      {p.best && <span className="best">개념</span>}{p.title}
                    </button>
                    {p.commentCount > 0 && <span className="muted"> [{p.commentCount}]</span>}
                  </td>
                  <td>{p.author}</td>
                  <td className="num">{p.up}</td>
                  <td className="num">{shortDate(p.createdAt)}</td>
                </tr>
                {openId === p.id && (
                  <tr className="detail-row">
                    <td colSpan={5}>
                      <PostDetail inline {...detailProps} />
                    </td>
                  </tr>
                )}
              </Fragment>
            ))}
          </tbody>
        </table>
      </div>
      <Pagination page={page} totalPages={list.totalPages} onChange={changePage} />
      {list.totalElements > 0 && <p className="muted page-info">전체 {list.totalElements}개 · {page + 1} / {list.totalPages} 페이지</p>}

      {/* 지금 페이지 목록에 없는 글(예: 새로 쓴 글을 불러오기 전)은 표 아래에 보여줌 */}
      {openId && !list.content.some((p) => p.id === openId) && <PostDetail {...detailProps} />}

      {writing && (
        <WriteModal
          initialTitle={draft?.title}
          initialContent={draft?.content}
          fromAi={!!draft}
          onClose={closeWriting}
          onCreated={(post) => {
            closeWriting();
            // 새 글은 전체글 1페이지 맨 위에 있음 (이미 그 화면이면 직접 다시 불러옴)
            if (filter === "all" && page === 0) loadPosts();
            else changeFilter("all");
            setOpenId(post.id);
          }}
        />
      )}
    </section>
  );
}

/** 글 내용·추천·댓글. inline이면 목록 표 안(누른 글 바로 아래)에 펼쳐짐 */
function PostDetail({ id, inline = false, onClose, onChanged, onDeleted }) {
  const { user, openAuth } = useAuth();
  const ref = useRef(null);
  const [post, setPost] = useState(null);
  const [error, setError] = useState("");
  const [comment, setComment] = useState("");

  // 로그인 상태가 바뀌면 다시 불러와서 내 추천 여부·삭제 버튼을 갱신
  useEffect(() => {
    setError("");
    api.fetchPost(id).then(setPost).catch((e) => setError(errorMessage(e, "글을 불러오지 못했어요.")));
  }, [id, user]);

  // 펼친 내용이 화면 밖이면 보이도록 스크롤
  useEffect(() => {
    ref.current?.scrollIntoView({ block: "nearest", behavior: "smooth" });
  }, [id]);

  const boxClass = inline ? "post-detail inline" : "panel post-detail";

  const run = async (action) => {
    setError("");
    try {
      const updated = await action();
      if (updated) setPost(updated);
      onChanged();
    } catch (e) {
      setError(errorMessage(e));
    }
  };

  const vote = (type) => (user ? run(() => api.votePost(id, type)) : openAuth("login"));
  const submitComment = (e) => {
    e.preventDefault();
    if (!comment.trim()) return;
    run(async () => {
      const updated = await api.addComment(id, comment.trim());
      setComment("");
      return updated;
    });
  };
  const removeComment = (commentId) => run(() => api.deleteComment(id, commentId));
  const remove = async () => {
    try {
      await api.deletePost(id);
      onDeleted();
    } catch (e) {
      setError(errorMessage(e));
    }
  };

  if (!post) {
    return <article ref={ref} className={boxClass}>{error ? <p className="err">{error}</p> : <p className="muted">불러오는 중이에요…</p>}</article>;
  }

  return (
    <article ref={ref} className={boxClass}>
      <div className="row between">
        <h3 style={{ fontSize: "1.25rem" }}>{post.best && <span className="best">개념</span>}{post.title}</h3>
        <button className="btn ghost small" type="button" onClick={onClose}>닫기</button>
      </div>
      <p className="muted" style={{ margin: "4px 0 0" }}>{post.author} · {shortDate(post.createdAt)}</p>
      <div className="post-body">{post.content}</div>

      <div className="votes">
        <button className="vote up" type="button" disabled={!!post.myVote} onClick={() => vote("UP")}><b>{post.up}</b>추천</button>
        <button className="vote down" type="button" disabled={!!post.myVote} onClick={() => vote("DOWN")}><b>{post.down}</b>비추천</button>
      </div>
      <p className="muted" style={{ textAlign: "center", margin: "0 0 12px", fontSize: ".9rem" }}>
        {!user ? "추천은 회원만 할 수 있어요." : post.myVote ? `이미 ${post.myVote === "UP" ? "추천" : "비추천"}한 글이에요.` : "한 글에 한 번만 누를 수 있어요."}
      </p>
      {post.canDelete && (
        <div className="row" style={{ justifyContent: "flex-end" }}>
          <button className="btn ghost small" type="button" onClick={remove}>{post.mine ? "삭제" : "관리자 삭제"}</button>
        </div>
      )}
      {error && <p className="err">{error}</p>}

      <h3 style={{ marginTop: 14 }}>댓글 {post.comments.length}</h3>
      <ul className="comments">
        {post.comments.map((c) => (
          <li key={c.id} className="comment-row">
            <span><b>{c.author}</b> {c.content}</span>
            {c.canDelete && (
              <button className="btn ghost small" type="button" onClick={() => removeComment(c.id)} aria-label={`${c.author}의 댓글 삭제`}>삭제</button>
            )}
          </li>
        ))}
      </ul>
      {user ? (
        <form className="row" style={{ marginTop: 12 }} onSubmit={submitComment}>
          <input type="text" value={comment} onChange={(e) => setComment(e.target.value)} placeholder="댓글을 입력하세요" aria-label="댓글" maxLength={300} style={{ flex: 1, minWidth: 160 }} />
          <button className="btn small" type="submit">댓글 등록</button>
        </form>
      ) : (
        <div className="notice" style={{ margin: "12px 0 0" }}>
          <span>댓글은 회원만 쓸 수 있어요.</span>
          <button className="btn small" type="button" onClick={() => openAuth("login")}>로그인</button>
        </div>
      )}
    </article>
  );
}

/** 글쓰기 창. initialTitle/initialContent가 있으면 채워서 열고, 등록은 사용자가 버튼을 눌러야만 됨 */
function WriteModal({ initialTitle = "", initialContent = "", fromAi = false, onClose, onCreated }) {
  const [title, setTitle] = useState(initialTitle);
  const [content, setContent] = useState(initialContent);
  const [error, setError] = useState("");
  const [busy, setBusy] = useState(false);

  const submit = async (e) => {
    e.preventDefault();
    if (!title.trim() || !content.trim()) {
      setError("제목과 내용을 입력하세요.");
      return;
    }
    setBusy(true);
    try {
      onCreated(await api.createPost(title.trim(), content.trim()));
    } catch (err) {
      setError(errorMessage(err));
      setBusy(false);
    }
  };

  return (
    <Modal title="새 글 쓰기" onClose={onClose}>
      <form onSubmit={submit}>
        {fromAi && <p className="notice-text" style={{ marginTop: 0 }}>AI 추천으로 채운 초안이에요. 후기를 덧붙이거나 고친 뒤 등록하세요.</p>}
        <label className="f" htmlFor="wTitle">제목</label>
        <input id="wTitle" type="text" value={title} onChange={(e) => setTitle(e.target.value)} maxLength={60} autoFocus />
        <label className="f" htmlFor="wBody">내용</label>
        <textarea id="wBody" value={content} onChange={(e) => setContent(e.target.value)} />
        <p className="err" role="alert">{error}</p>
        <div className="row" style={{ justifyContent: "flex-end" }}>
          <button className="btn ghost" type="button" onClick={onClose}>취소</button>
          <button className="btn" type="submit" disabled={busy}>등록</button>
        </div>
      </form>
    </Modal>
  );
}
