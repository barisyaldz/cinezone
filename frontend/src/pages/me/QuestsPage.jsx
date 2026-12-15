import { useEffect, useState } from 'react'
import { FiTarget, FiCheckCircle, FiLock } from 'react-icons/fi'
import AppSpinner from '../../components/common/AppSpinner'
import TagBadge from '../../components/common/TagBadge'
import { getMyQuests } from '../../api/questsApi'
import { goalSentence } from '../../utils/questGoal'

/** Seviye merdiveni: her seviye bir basamak; geçilenler renkli, sıradaki vurgulu, ilerisi kilitli. */
function LevelLadder({ quest }) {
  return (
    <div style={{ display: 'flex', gap: '.4rem', flexWrap: 'wrap', marginTop: '.8rem' }}>
      {quest.levels.map(l => {
        const current = !quest.completed && l.levelNo === quest.currentLevel
        return (
          <div key={l.levelNo} style={{
            display: 'flex', alignItems: 'center', gap: '.4rem',
            padding: '.3rem .55rem', borderRadius: 10, fontSize: '.76rem',
            border: `1px solid ${current ? 'var(--ct-primary)' : 'var(--ct-border)'}`,
            background: current ? 'var(--ct-primary-light)' : 'transparent',
            opacity: l.completed || current ? 1 : 0.55,
          }}>
            <span style={{ fontWeight: 700, color: l.completed ? 'var(--ct-success)' : 'var(--ct-text-muted)', display: 'inline-flex', alignItems: 'center', gap: '.2rem' }}>
              {l.completed ? <FiCheckCircle size={12} /> : !current && <FiLock size={11} />}
              {l.target} {quest.unit}
            </span>
            {l.rewardTag && (
              <span style={{ filter: l.completed ? 'none' : 'grayscale(.6)' }}><TagBadge tag={l.rewardTag} size="sm" /></span>
            )}
          </div>
        )
      })}
    </div>
  )
}

/** Kullanıcının görev sekmesi: her görev tek kart, sıradaki seviyeye doğru ilerleme çubuğu. */
export default function QuestsPage() {
  const [quests, setQuests] = useState(null)

  useEffect(() => { getMyQuests().then(r => setQuests(r.data)).catch(() => setQuests([])) }, [])

  if (!quests) return <AppSpinner text="Görevler yükleniyor…" />

  const done = quests.filter(q => q.completed).length

  return (
    <div style={{ maxWidth: 820, margin: '0 auto', padding: '2rem 1rem' }}>
      <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'baseline', marginBottom: '1.25rem', flexWrap: 'wrap', gap: '.5rem' }}>
        <h1 style={{ fontSize: '1.4rem', fontWeight: 800, display: 'flex', alignItems: 'center', gap: '.5rem' }}><FiTarget /> Görevler</h1>
        {quests.length > 0 && (
          <span style={{ color: 'var(--ct-text-muted)', fontSize: '.9rem' }}>{done} / {quests.length} tamamlandı</span>
        )}
      </div>

      {quests.length === 0 ? (
        <div className="ct-card" style={{ padding: '2rem', textAlign: 'center', color: 'var(--ct-text-muted)' }}>
          Şu anda aktif görev yok. Yeni görev eklendiğinde bildirim alacaksınız.
        </div>
      ) : (
        <div style={{ display: 'flex', flexDirection: 'column', gap: '.9rem' }}>
          {quests.map(q => {
            const pct = Math.min(100, Math.round((q.progress / q.target) * 100))
            const goal = goalSentence(q.type, q.target, q.genreLabel)
            const levelled = q.levels.length > 1
            const currentReward = q.levels.find(l => l.levelNo === q.currentLevel)?.rewardTag
            return (
              <div key={q.id} className="ct-card" style={{ padding: '1.1rem 1.25rem', borderColor: q.completed ? 'rgba(16,185,129,.4)' : undefined }}>
                <div style={{ display: 'flex', justifyContent: 'space-between', gap: '1rem', alignItems: 'flex-start', marginBottom: '.6rem' }}>
                  <div style={{ minWidth: 0 }}>
                    <div style={{ fontWeight: 800, display: 'flex', alignItems: 'center', gap: '.4rem', flexWrap: 'wrap' }}>
                      {q.completed
                        ? <FiCheckCircle style={{ color: 'var(--ct-success)', flexShrink: 0 }} />
                        : <span aria-hidden>{q.typeEmoji}</span>}
                      {q.title}
                      {levelled && (
                        <span style={{ fontSize: '.72rem', fontWeight: 700, padding: '.1rem .45rem', borderRadius: 999, background: 'var(--ct-primary-light)', color: 'var(--ct-secondary)' }}>
                          {q.completed ? 'Tüm seviyeler' : `Seviye ${q.currentLevel} / ${q.levels.length}`}
                        </span>
                      )}
                    </div>
                    <div style={{ fontSize: '.84rem', color: 'var(--ct-text-muted)', marginTop: '.2rem' }}>
                      {q.completed ? 'Görevin tüm seviyelerini tamamladın!' : goal.charAt(0).toUpperCase() + goal.slice(1)}
                      {q.description && <> · {q.description}</>}
                    </div>
                  </div>
                  <span style={{ fontWeight: 700, fontSize: '.88rem', whiteSpace: 'nowrap', color: q.completed ? 'var(--ct-success)' : 'var(--ct-text)' }}>
                    {q.completed ? 'Tamamlandı' : `${q.progress} / ${q.target} ${q.unit}`}
                  </span>
                </div>
                <div style={{ height: 8, background: 'var(--ct-bg-elevated)', borderRadius: 999, overflow: 'hidden' }}>
                  <div style={{ width: `${pct}%`, height: '100%', borderRadius: 999, background: q.completed ? 'var(--ct-success)' : 'var(--ct-primary)', transition: 'width .4s' }} />
                </div>
                {levelled ? (
                  <LevelLadder quest={q} />
                ) : currentReward && (
                  <div style={{ display: 'flex', alignItems: 'center', gap: '.45rem', marginTop: '.7rem', fontSize: '.8rem', color: 'var(--ct-text-muted)' }}>
                    {q.completed ? 'Kazandığın unvan:' : 'Ödül:'}
                    <span style={{ opacity: q.completed ? 1 : 0.55, filter: q.completed ? 'none' : 'grayscale(.6)' }}>
                      <TagBadge tag={currentReward} size="sm" />
                    </span>
                  </div>
                )}
              </div>
            )
          })}
        </div>
      )}
    </div>
  )
}
