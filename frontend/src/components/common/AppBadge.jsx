export default function AppBadge({ children, variant = 'purple', style = {} }) {
  return (
    <span className={`ct-badge ct-badge-${variant}`} style={style}>
      {children}
    </span>
  )
}
