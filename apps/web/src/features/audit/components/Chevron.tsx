/** 펼침 버튼의 화살표. 펼치면 아래를 향한다 */
export function Chevron({ open }: { open: boolean }) {
  return (
    <svg
      aria-hidden="true"
      viewBox="0 0 12 12"
      className={`size-3 shrink-0 translate-y-px text-ink-muted transition-transform duration-200 ease-out ${open ? "rotate-90" : ""}`}
    >
      <path
        d="M4 2.5 7.5 6 4 9.5"
        fill="none"
        stroke="currentColor"
        strokeWidth="1.6"
        strokeLinecap="round"
        strokeLinejoin="round"
      />
    </svg>
  );
}
