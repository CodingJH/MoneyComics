// run-next.cmd가 불러온다. Next.js가 창 제목을 next-server로 바꾸지 못하게 막아 "mail-next"로 유지한다.
Object.defineProperty(process, "title", { get: () => "mail-next", set: () => {} });
