import { Component } from 'react'
import { FiAlertTriangle, FiHome, FiRefreshCw } from 'react-icons/fi'

export default class ErrorBoundary extends Component {
  constructor(props) {
    super(props)
    this.state = { hasError: false, error: null }
  }

  static getDerivedStateFromError(error) {
    return { hasError: true, error }
  }

  componentDidCatch(error, info) {
    console.error('[ErrorBoundary]', error, info)
  }

  render() {
    if (!this.state.hasError) return this.props.children

    return (
      <div style={{
        minHeight: '100vh', display: 'flex', flexDirection: 'column',
        alignItems: 'center', justifyContent: 'center',
        background: 'var(--ct-bg)', color: 'var(--ct-text)', padding: '2rem', textAlign: 'center',
      }}>
        <FiAlertTriangle size={56} style={{ color: 'var(--ct-warning)', marginBottom: '1.5rem' }} />
        <h1 style={{ fontSize: '1.5rem', fontWeight: 800, marginBottom: '.5rem' }}>Bir şeyler ters gitti</h1>
        <p style={{ color: 'var(--ct-text-muted)', marginBottom: '2rem', maxWidth: 400 }}>
          Beklenmedik bir hata oluştu. Sayfayı yenilemeyi veya ana sayfaya dönmeyi deneyin.
        </p>
        <div style={{ display: 'flex', gap: '1rem' }}>
          <button
            className="btn-primary-ct"
            onClick={() => { this.setState({ hasError: false, error: null }); window.location.href = '/' }}
          >
            <FiHome /> Ana Sayfaya Dön
          </button>
          <button className="btn-ghost-ct" onClick={() => window.location.reload()}>
            <FiRefreshCw /> Yenile
          </button>
        </div>
        {this.state.error && (
          <details style={{ marginTop: '2rem', fontSize: '.78rem', color: 'var(--ct-text-dim)', maxWidth: 600, textAlign: 'left' }}>
            <summary style={{ cursor: 'pointer' }}>Teknik detay</summary>
            <pre style={{ marginTop: '.5rem', overflow: 'auto' }}>{this.state.error.toString()}</pre>
          </details>
        )}
      </div>
    )
  }
}
