import { copyFileSync, mkdirSync } from 'node:fs'
const destination = new URL('./public/practice-runtime/python/', import.meta.url)
mkdirSync(destination, { recursive: true })
for (const file of [
  'pyodide.mjs',
  'pyodide.asm.js',
  'pyodide.asm.wasm',
  'pyodide-lock.json',
  'python_stdlib.zip',
]) {
  copyFileSync(new URL('./node_modules/pyodide/' + file, import.meta.url), new URL(file, destination))
}
