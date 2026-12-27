type Props = { size?: number };

const line = (size: number) => ({
  width: size, height: size, viewBox: "0 0 24 24", "aria-hidden": true, fill: "none", stroke: "currentColor",
  strokeWidth: 2, strokeLinecap: "round" as const, strokeLinejoin: "round" as const,
});

export const InboxIcon = ({ size = 20 }: Props) => <svg {...line(size)}><path d="M4 13 6.5 5h11L20 13v6H4zM4 13h5l1.5 2.5h3L15 13h5" /></svg>;
export const SentIcon = ({ size = 20 }: Props) => <svg {...line(size)}><path d="M21 3 10 14M21 3l-7 18-4-7-7-4z" /></svg>;
export const DraftIcon = ({ size = 20 }: Props) => <svg {...line(size)}><path d="M6 3h8l4 4v14H6zM9 12h6M9 16h4" /></svg>;
export const JunkIcon = ({ size = 20 }: Props) => <svg {...line(size)}><path d="M8 3h8l5 5v8l-5 5H8l-5-5V8zM12 8v5M12 16.5v.01" /></svg>;
export const TrashIcon = ({ size = 20 }: Props) => <svg {...line(size)}><path d="M4 7h16M9 7V4h6v3M6 7l1 13h10l1-13M10 11v5M14 11v5" /></svg>;
export const FolderIcon = ({ size = 20 }: Props) => <svg {...line(size)}><path d="M3 6h6l2 2h10v11H3z" /></svg>;
export const ShieldIcon = ({ size = 20 }: Props) => <svg {...line(size)}><path d="M12 3 4.5 6v5.5c0 4.5 3 8 7.5 9.5 4.5-1.5 7.5-5 7.5-9.5V6zM8.5 12l2.5 2.5 4.5-5" /></svg>;
export const PenIcon = ({ size = 20 }: Props) => <svg {...line(size)}><path d="m4 20 1-4.5L16.5 4 20 7.5 8.5 19zM14 6.5 17.5 10" /></svg>;
export const ClipIcon = ({ size = 18 }: Props) => <svg {...line(size)}><path d="m20 11-8.5 8.5a5 5 0 0 1-7-7L13 4a3.3 3.3 0 0 1 4.7 4.7l-8.4 8.4a1.7 1.7 0 0 1-2.4-2.4L14.5 7" /></svg>;
export const SearchIcon = ({ size = 20 }: Props) => <svg {...line(size)}><circle cx="11" cy="11" r="6.5" /><path d="m16 16 4.5 4.5" /></svg>;
export const CloseIcon = ({ size = 22 }: Props) => <svg {...line(size)}><path d="m6 6 12 12M18 6 6 18" /></svg>;
export const BackIcon = ({ size = 20 }: Props) => <svg {...line(size)}><path d="m15 5-7 7 7 7" /></svg>;
export const NextIcon = ({ size = 20 }: Props) => <svg {...line(size)}><path d="m9 5 7 7-7 7" /></svg>;
export const RefreshIcon = ({ size = 20 }: Props) => <svg {...line(size)}><path d="M20 11a8 8 0 1 0-2 6M20 5v6h-6" /></svg>;
export const StarIcon = ({ size = 20, filled = false }: Props & { filled?: boolean }) => (
  <svg {...line(size)} fill={filled ? "currentColor" : "none"}><path d="m12 3.5 2.6 5.4 5.9.8-4.3 4.1 1 5.9-5.2-2.8-5.2 2.8 1-5.9L3.500 9.700l5.900-.8z" /></svg>
);
