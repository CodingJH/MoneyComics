type Props = { size?: number };

const svg = (size: number) => ({ width: size, height: size, viewBox: "0 0 24 24", "aria-hidden": true as const });

export const PlayIcon = ({ size = 24 }: Props) => (
  <svg {...svg(size)} fill="currentColor"><path d="M8 5.6v12.8c0 .8.9 1.3 1.6.8l9.6-6.4a1 1 0 0 0 0-1.6L9.6 4.8C8.9 4.3 8 4.8 8 5.6Z" /></svg>
);

export const SearchIcon = ({ size = 22 }: Props) => (
  <svg {...svg(size)} fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round"><circle cx="11" cy="11" r="6.5" /><path d="m16 16 4.5 4.5" /></svg>
);

export const MenuIcon = ({ size = 24 }: Props) => (
  <svg {...svg(size)} fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round"><path d="M4 7h16M4 12h16M4 17h16" /></svg>
);

export const CloseIcon = ({ size = 24 }: Props) => (
  <svg {...svg(size)} fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round"><path d="m6 6 12 12M18 6 6 18" /></svg>
);

const line = (size: number) => ({ ...svg(size), fill: "none", stroke: "currentColor", strokeWidth: 2, strokeLinecap: "round" as const, strokeLinejoin: "round" as const });

export const LinkIcon = ({ size = 20 }: Props) => (
  <svg {...line(size)}><path d="M10 14a4 4 0 0 0 5.7 0l3.1-3.1a4 4 0 0 0-5.7-5.7l-1 1M14 10a4 4 0 0 0-5.7 0l-3.1 3.1a4 4 0 0 0 5.7 5.7l1-1" /></svg>
);
export const CheckIcon = ({ size = 20 }: Props) => <svg {...line(size)}><path d="m5 12.5 4.5 4.5L19 7.5" /></svg>;
export const ExternalIcon = ({ size = 20 }: Props) => (
  <svg {...line(size)}><path d="M14 4h6v6M20 4l-9 9M18 14v4a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h4" /></svg>
);
export const TheaterIcon = ({ size = 20 }: Props) => <svg {...line(size)}><rect x="3" y="6" width="18" height="12" rx="2" /></svg>;
export const PlaylistIcon = ({ size = 20 }: Props) => (
  <svg {...line(size)}><path d="M4 6h16M4 11h10M4 16h7" /><path d="M16 13.5v6l5-3z" fill="currentColor" /></svg>
);
export const LeftIcon = ({ size = 22 }: Props) => <svg {...line(size)}><path d="m15 5-7 7 7 7" /></svg>;
export const RightIcon = ({ size = 22 }: Props) => <svg {...line(size)}><path d="m9 5 7 7-7 7" /></svg>;
export const VideoIcon = ({ size = 20 }: Props) => (
  <svg {...line(size)}><rect x="3" y="5" width="18" height="14" rx="3" /><path d="M10 9.2v5.6l4.8-2.8z" fill="currentColor" /></svg>
);
export const ShortsIcon = ({ size = 20 }: Props) => (
  <svg {...line(size)}><rect x="6" y="3" width="12" height="18" rx="3" /><path d="M10.5 9.2v5.6l4.3-2.8z" fill="currentColor" /></svg>
);
export const LiveIcon = ({ size = 20 }: Props) => (
  <svg {...line(size)}><circle cx="12" cy="12" r="2" fill="currentColor" /><path d="M8 16a5.7 5.7 0 0 1 0-8M16 8a5.7 5.7 0 0 1 0 8M5 19a9.9 9.9 0 0 1 0-14M19 5a9.9 9.9 0 0 1 0 14" /></svg>
);
export const MailIcon = ({ size = 20 }: Props) => <svg {...line(size)}><rect x="3" y="5" width="18" height="14" rx="2" /><path d="m4 7 8 6 8-6" /></svg>;
