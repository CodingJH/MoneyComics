"use client";

export default function ErrorPage() {
  return (
    <div className="wrap section">
      <h1 className="title">내용을 불러오지 못했습니다</h1>
      <p style={{ margin: "20px 0 32px" }}>서버와 연결이 원활하지 않습니다. 잠시 후 다시 시도해 주세요.</p>
      <button type="button" className="button" style={{ border: 0, cursor: "pointer" }} onClick={() => location.reload()}>
        다시 시도
      </button>
    </div>
  );
}
