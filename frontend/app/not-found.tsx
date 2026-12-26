import Link from "next/link";

export default function NotFound() {
  return (
    <div className="wrap section">
      <h1 className="title">찾는 페이지가 없습니다</h1>
      <p style={{ margin: "20px 0 32px" }}>주소가 바뀌었거나 삭제된 페이지입니다.</p>
      <Link className="button" href="/">홈으로 가기</Link>
    </div>
  );
}
