import type { Language, Problem } from './problems'
import { pythonSolutions, javaSolutions } from './solutions'

export function javaType(type: string) {
  return type.replace('number', 'int').replace('string', 'String')
}
function signature(p: Problem) {
  const args = p.params
    .split(', ')
    .map((param) => {
      const [name, type] = param.split(': ')
      return javaType(type) + ' ' + name
    })
    .join(', ')
  return 'public ' + javaType(p.returns) + ' solve(' + args + ')'
}
function javaSource(p: Problem, body: string) {
  return 'import java.util.*;\n\npublic class Solution {\n  ' + signature(p) + ' {\n' + body + '\n  }\n}'
}
export function template(p: Problem, language: 'Python' | 'Java') {
  if (language === 'Java')
    return javaSource(
      p,
      '    // 在这里写下你的思路\n    ' +
        (p.returns === 'boolean'
          ? 'return false;'
          : p.returns === 'number'
            ? 'return 0;'
            : 'return new ' + javaType(p.returns) + ' {};'),
    )
  return 'def solve(' + p.params.replace(/: [^,]+/g, '') + '):\n    # 在这里写下你的思路\n    pass'
}
export function reference(p: Problem, language: Language) {
  if (language === 'Python') return pythonSolutions[p.id]
  if (language === 'Java') return javaSource(p, javaSolutions[p.id])
  if (language === 'TypeScript')
    return p.solution.replace(/^function solve\(.*\)/, 'function solve(' + p.params + '): ' + p.returns)
  return p.solution
}
