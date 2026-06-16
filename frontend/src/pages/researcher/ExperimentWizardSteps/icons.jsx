const Ico = ({ children, size = 14 }) => (
  <svg viewBox="0 0 24 24" fill="none" stroke="currentColor"
    strokeWidth="2" strokeLinecap="round" strokeLinejoin="round"
    style={{ width: size, height: size, flexShrink: 0 }}>
    {children}
  </svg>
)

export const IcoCheck = () => <Ico><polyline points="20 6 9 17 4 12"/></Ico>
export const IcoX     = () => <Ico><line x1="18" y1="6" x2="6" y2="18"/><line x1="6" y1="6" x2="18" y2="18"/></Ico>
export const IcoPlus  = () => <Ico><line x1="12" y1="5" x2="12" y2="19"/><line x1="5" y1="12" x2="19" y2="12"/></Ico>
export const IcoLeft  = () => <Ico><polyline points="15 18 9 12 15 6"/></Ico>
export const IcoRight = () => <Ico><polyline points="9 18 15 12 9 6"/></Ico>
export const IcoEdit  = () => <Ico><path d="M11 4H4a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7"/><path d="M18.5 2.5a2.121 2.121 0 0 1 3 3L12 15l-4 1 1-4 9.5-9.5z"/></Ico>
export const IcoTrash = () => <Ico><polyline points="3 6 5 6 21 6"/><path d="M19 6l-1 14H6L5 6"/><path d="M10 11v6"/><path d="M14 11v6"/><path d="M9 6V4h6v2"/></Ico>
export const IcoBolt  = () => <Ico size={22}><polygon points="13 2 3 14 12 14 11 22 21 10 12 10 13 2"/></Ico>
