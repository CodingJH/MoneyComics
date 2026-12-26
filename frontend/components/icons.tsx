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
