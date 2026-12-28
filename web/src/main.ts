import { createApp } from 'vue'
import './base.css'
import { resolveApp } from './modules'

// Existing campus bookmarks still open their original page.
if (
  location.pathname === '/' &&
  /^#(home|students|classes|courses|grades|accounts|audit)(\?|$)/.test(location.hash)
) {
  history.replaceState(null, '', '/campus' + location.hash)
}
if (location.pathname.startsWith('/campus')) {
  document.querySelector('link[rel=icon]')?.setAttribute('href', '/favicon.svg')
}
window.addEventListener('pageshow', (e) => {
  if (e.persisted) location.reload()
})
createApp(resolveApp(location.pathname)).mount('#app')
