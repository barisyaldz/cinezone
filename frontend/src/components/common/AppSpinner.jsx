export default function AppSpinner({ size = 36, text = '' }) {
  return (
    <div style={{ display: 'flex', flexDirection: 'column', alignItems: 'center', gap: '1rem', padding: '3rem' }}>
      <div
        style={{
          width: size, height: size,
          border: '3px solid var(--ct-border)',
          borderTopColor: 'var(--ct-primary)',
          borderRadius: '50%',
          animation: 'spin .7s linear infinite',
        }}
      />
      {text && <p style={{ color: 'var(--ct-text-muted)', fontSize: '.9rem' }}>{text}</p>}
    </div>
  )
}
