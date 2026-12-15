/** Backend'deki QuestService.goalSentence ile aynı cümle; formda canlı önizleme için. */
export function goalSentence(type, target, genreLabel) {
  const scope = genreLabel ? `${genreLabel} türünde ` : ''
  const n = `${target || '?'} `
  switch (type) {
    case 'WATCH_HOURS': return `${scope}${n}saat film izle`
    case 'FILMS_WATCHED': return `${scope}${n}farklı film izle`
    case 'COMMENT_COUNT': return `${scope}${n}filme yorum yap`
    case 'LIKE_COUNT': return `${scope}${n}film beğen`
    case 'RATING_COUNT': return `${scope}${n}film puanla`
    case 'MUST_WATCH_COUNT': return `${scope}${n}filmi Mutlaka İzlemelisin listene ekle`
    case 'MESSAGE_PARTNERS': return `${n}farklı kişiyle karşılıklı sohbet et`
    case 'MESSAGE_POINTS': return `${n}sohbet puanı kazan (100 karşılıklı mesaj = 1 puan)`
    default: return ''
  }
}
