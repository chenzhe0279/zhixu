import { template } from './templates'
export type Language = 'JavaScript' | 'TypeScript' | 'Python' | 'Java'
export type Case = { args: unknown[]; expected: unknown }
export type Problem = {
  id: string
  title: string
  topic: string
  level: '入门' | '进阶' | '挑战'
  description: string
  limits: string
  params: string
  returns: string
  hints: string[]
  explanation: string
  complexity: string
  solution: string
  cases: Case[]
}
function cases(...rows: [unknown[], unknown][]): Case[] {
  return rows.map(([args, expected]) => ({ args, expected }))
}
export function starter(p: Problem, language: Language) {
  if (language === 'Python' || language === 'Java') return template(p, language)
  const args = language === 'JavaScript' ? p.params.replace(/: [^,]+/g, '') : p.params
  return (
    'function solve(' +
    args +
    ')' +
    (language === 'TypeScript' ? ': ' + p.returns : '') +
    ' {\n  // 在这里写下你的思路\n  \n}'
  )
}
export const problems: Problem[] = [
  {
    id: 'pair',
    title: '凑成目标值',
    topic: '哈希表',
    level: '入门',
    description:
      '给定一个整数数组 nums 和目标值 target，找出两个不同位置的数，使它们的和等于 target。返回这两个位置的下标，较小的在前。没有符合条件的组合时返回空数组。',
    limits: '下标从 0 开始。数组长度为 0 到 10 000，元素和目标值的绝对值不超过 10⁶。至多存在一组答案。',
    params: 'nums: number[], target: number',
    returns: 'number[]',
    hints: [
      '对于当前数字 x，要找的另一个数字是 target − x。',
      '用 Map 保存已经遍历过的数字和下标。先查找，再存入当前数字，避免重复使用同一个位置。',
    ],
    explanation:
      '遍历数组时，记录已经出现过的值与下标。若差值在表中，之前的下标一定更小，可以直接返回。遍历结束仍未匹配时返回空数组。',
    complexity: '时间 O(n)，空间 O(n)',
    solution: `function solve(nums, target) {
  const seen = new Map()
  for (let i = 0; i < nums.length; i++) {
    const need = target - nums[i]
    if (seen.has(need)) return [seen.get(need), i]
    seen.set(nums[i], i)
  }
  return []
}`,
    cases: cases(
      [
        [[4, 7, 1, 9], 10],
        [2, 3],
      ],
      [
        [[3, 3], 6],
        [0, 1],
      ],
      [
        [[0, 8, -2], -2],
        [0, 2],
      ],
      [[[], 4], []],
      [[[2], 4], []],
      [
        [[-9, 5, 1, 7], -4],
        [0, 1],
      ],
      [[[2, 6, 10, 11], 15], []],
      [
        [[0, 0], 0],
        [0, 1],
      ],
      [
        [[1, 2, 3, 4, 5], 9],
        [3, 4],
      ],
      [
        [[1000000, -1000000], 0],
        [0, 1],
      ],
    ),
  },
  {
    id: 'balance',
    title: '平衡位置',
    topic: '数组',
    level: '入门',
    description:
      '找出数组中第一个左右两侧元素之和相等的位置。该位置的元素不参与求和。没有这样的位置时返回 -1。',
    limits: '数组长度 0 到 10 000，元素为绝对值不超过 10⁵ 的整数。空区间的和为 0。',
    params: 'nums: number[]',
    returns: 'number',
    hints: ['可以先算出总和。', '右侧和等于总和减去左侧和与当前位置的值。'],
    explanation: '用一个变量保存左侧和。每次检查当前元素后，把它加入左侧和。无需为每个位置重新求和。',
    complexity: '时间 O(n)，空间 O(1)',
    solution: `function solve(nums) {
  const total = nums.reduce((a, b) => a + b, 0)
  let left = 0
  for (let i = 0; i < nums.length; i++) {
    if (left === total - left - nums[i]) return i
    left += nums[i]
  }
  return -1
}`,
    cases: cases(
      [[[1, 2, 3, 3]], 2],
      [[[0, 0, 0]], 0],
      [[[]], -1],
      [[[5]], 0],
      [[[1, 2, 4]], -1],
      [[[-1, 0, 1]], -1],
      [[[4, -2, 2]], 0],
      [[[3, -3, 8]], 2],
    ),
  },
  {
    id: 'rotate',
    title: '循环移位',
    topic: '数组',
    level: '入门',
    description: '把数组向右循环移动 k 个位置，返回移动后的数组。最后一个元素移到最前面算一次移动。',
    limits: '数组长度 0 到 10 000，k 为 0 到 10⁹ 的整数。',
    params: 'nums: number[], k: number',
    returns: 'number[]',
    hints: ['移动数组长度次，数组就会回到原来的顺序。', '把末尾的 k % n 个元素移到开头。记得先处理空数组。'],
    explanation: '除去完整的循环后，剩余移动量决定切分位置。按相反顺序拼接两段切片。',
    complexity: '时间 O(n)，空间 O(n)',
    solution: `function solve(nums, k) {
  if (!nums.length) return []
  const cut = nums.length - k % nums.length
  return nums.slice(cut).concat(nums.slice(0, cut))
}`,
    cases: cases(
      [
        [[1, 2, 3, 4], 1],
        [4, 1, 2, 3],
      ],
      [
        [[8, 5, 2], 5],
        [5, 2, 8],
      ],
      [[[], 8], []],
      [[[1], 9], [1]],
      [
        [[1, 2], 0],
        [1, 2],
      ],
      [
        [[0, -1, 2], 3],
        [0, -1, 2],
      ],
      [
        [[1, 2, 3], 1000000000],
        [3, 1, 2],
      ],
      [
        [[1, 1, 2], 2],
        [1, 2, 1],
      ],
    ),
  },
  {
    id: 'unique',
    title: '最早的独特字符',
    topic: '哈希表',
    level: '入门',
    description: '给定一个字符串，返回第一个只出现一次的字符的下标。若所有字符都重复出现，返回 -1。',
    limits: '字符串只含小写英文字母，长度 0 到 10 000。',
    params: 's: string',
    returns: 'number',
    hints: ['先统计每个字符的出现次数。', '第二次遍历时按照原来的顺序查找。'],
    explanation: '用 Map 做频次表，再扫描原字符串。这样可以同时满足唯一性与最早出现的条件。',
    complexity: '时间 O(n)，空间 O(1)，字母表只有 26 个字符',
    solution: `function solve(s) {
  const counts = new Map()
  for (const ch of s) counts.set(ch, (counts.get(ch) ?? 0) + 1)
  for (let i = 0; i < s.length; i++) {
    if (counts.get(s[i]) === 1) return i
  }
  return -1
}`,
    cases: cases(
      [['abac'], 1],
      [['aabb'], -1],
      [[''], -1],
      [['z'], 0],
      [['abbaq'], 4],
      [['xyxzy'], 3],
      [['ccbcba'], 5],
      [['zzxxyyz'], -1],
    ),
  },
  {
    id: 'mirror',
    title: '镜像字串',
    topic: '双指针',
    level: '入门',
    description: '忽略大小写和所有非字母、非数字的字符，判断剩下的字符串从左读和从右读是否相同。',
    limits: '只含 ASCII 字符，长度 0 到 10 000。空字符串视为镜像字串。',
    params: 's: string',
    returns: 'boolean',
    hints: ['两端分别放一个指针。', '每次比较前跳过不需要的字符，遇到不相等的字符即可结束。'],
    explanation: '从两侧向中间移动，只比较有效字符。指针相遇前没有任何不匹配，说明字符串满足要求。',
    complexity: '时间 O(n)，空间 O(1)',
    solution: `function solve(s) {
  let l = 0, r = s.length - 1
  while (l < r) {
    if (!/[a-z0-9]/i.test(s[l])) { l++; continue }
    if (!/[a-z0-9]/i.test(s[r])) { r--; continue }
    if (s[l].toLowerCase() !== s[r].toLowerCase()) return false
    l++
    r--
  }
  return true
}`,
    cases: cases(
      [['A-b, a'], true],
      [['a2b'], false],
      [[''], true],
      [['!?'], true],
      [['a'], true],
      [['1 2 1'], true],
      [['a1A2'], false],
      [['No lemon, no melon'], true],
    ),
  },
  {
    id: 'merge',
    title: '合并有序队列',
    topic: '双指针',
    level: '入门',
    description: '两个数组分别按非降序排列。把它们合并成一个非降序数组，并保留所有重复值。',
    limits: '两个数组长度之和不超过 10 000，元素均为整数。',
    params: 'a: number[], b: number[]',
    returns: 'number[]',
    hints: ['每次只需要比较两个队列最前面的元素。', '其中一队耗尽后，直接接上另一队的剩余部分。'],
    explanation: '两个指针分别指出下一项。每次取较小值，直到至少一个数组取完。',
    complexity: '时间 O(n + m)，空间 O(n + m)',
    solution: `function solve(a, b) {
  const out = []
  let i = 0, j = 0
  while (i < a.length && j < b.length) {
    out.push(a[i] <= b[j] ? a[i++] : b[j++])
  }
  return out.concat(a.slice(i), b.slice(j))
}`,
    cases: cases(
      [
        [
          [1, 4],
          [2, 3],
        ],
        [1, 2, 3, 4],
      ],
      [
        [[1, 1], [1]],
        [1, 1, 1],
      ],
      [[[], []], []],
      [[[], [7]], [7]],
      [[[0], []], [0]],
      [
        [
          [-4, 2],
          [-3, -2],
        ],
        [-4, -3, -2, 2],
      ],
      [
        [[1], [5, 8]],
        [1, 5, 8],
      ],
      [
        [[7, 8], [2]],
        [2, 7, 8],
      ],
    ),
  },
  {
    id: 'brackets',
    title: '括号配对',
    topic: '栈',
    level: '入门',
    description:
      '给定只包含圆括号、方括号和花括号的字符串。每个左括号必须由同类右括号按正确的嵌套顺序闭合。判断是否合法。',
    limits: '字符串长度 0 到 10 000。空字符串合法。',
    params: 's: string',
    returns: 'boolean',
    hints: ['最后打开的括号应该最先关闭。', '可以把期待的右括号压入栈，遇到右括号就检查栈顶。'],
    explanation: '遇到左括号时压入对应右括号。遇到右括号时弹出并检查，最终栈必须为空。',
    complexity: '时间 O(n)，空间 O(n)',
    solution: `function solve(s) {
  const pairs = { '(': ')', '[': ']', '{': '}' }
  const stack = []
  for (const ch of s) {
    if (pairs[ch]) stack.push(pairs[ch])
    else if (stack.pop() !== ch) return false
  }
  return stack.length === 0
}`,
    cases: cases(
      [['{[()]}'], true],
      [['([)]'], false],
      [[''], true],
      [['('], false],
      [[')'], false],
      [['{}[]()'], true],
      [['{{}}]'], false],
      [['[([]{})]'], true],
    ),
  },
  {
    id: 'lower',
    title: '第一个不小于目标的位置',
    topic: '二分查找',
    level: '入门',
    description:
      '在非降序数组中找到第一个大于或等于 target 的元素下标。如果所有元素都小于 target，返回数组长度。请使用二分查找。',
    limits: '数组长度 0 到 100 000，元素与目标值均为整数。下标从 0 开始。',
    params: 'nums: number[], target: number',
    returns: 'number',
    hints: ['把查找范围设为左闭右开区间 [lo, hi)。', '中点满足条件时，答案可能就是中点，也可能更靠左。'],
    explanation:
      '维护一个可能包含边界的区间。中点小于目标时排除中点及左侧，否则缩小上界。两端重合时即为插入位置。',
    complexity: '时间 O(log n)，空间 O(1)',
    solution: `function solve(nums, target) {
  let lo = 0, hi = nums.length
  while (lo < hi) {
    const mid = Math.floor((lo + hi) / 2)
    if (nums[mid] < target) lo = mid + 1
    else hi = mid
  }
  return lo
}`,
    cases: cases(
      [[[1, 2, 2, 5], 2], 1],
      [[[2, 4, 8], 3], 1],
      [[[], 3], 0],
      [[[3], 4], 1],
      [[[3], 2], 0],
      [[[2, 2, 2], 2], 0],
      [[[-6, -4, 0], -5], 1],
      [[[1, 3, 7], 8], 3],
    ),
  },
  {
    id: 'stairs',
    title: '台阶路线数',
    topic: '动态规划',
    level: '入门',
    description: '一次可以走 1 级或 2 级台阶。从第 0 级走到第 n 级，总共有多少种不同的走法？',
    limits: 'n 是 0 到 45 的整数。原地不动算一种走法。',
    params: 'n: number',
    returns: 'number',
    hints: ['想想最后一步从哪一级出发。', '到达第 i 级的路线数为前两级路线数之和。'],
    explanation: '初始的 0 级和 1 级各有一种走法。用两个变量滚动保存上两级的答案，避免递归重复计算。',
    complexity: '时间 O(n)，空间 O(1)',
    solution: `function solve(n) {
  let a = 1, b = 1
  for (let i = 2; i <= n; i++) {
    const next = a + b
    a = b
    b = next
  }
  return b
}`,
    cases: cases(
      [[3], 3],
      [[5], 8],
      [[0], 1],
      [[1], 1],
      [[2], 2],
      [[8], 34],
      [[20], 10946],
      [[45], 1836311903],
    ),
  },
  {
    id: 'window',
    title: '最长无重复片段',
    topic: '滑动窗口',
    level: '进阶',
    description: '找出字符串中不含重复字符的最长连续片段，返回它的长度。',
    limits: '仅含小写英文字母，长度 0 到 10 000。',
    params: 's: string',
    returns: 'number',
    hints: ['用左右指针维护一个没有重复字符的窗口。', '记录字符上次出现的位置。左边界只能向右移动。'],
    explanation:
      '右端加入新字符时，如果它已在窗口内，就将左边界移到上次出现的位置之后。更新每一步的最长长度。',
    complexity: '时间 O(n)，空间 O(1)，字母表只有 26 个字符',
    solution: `function solve(s) {
  const last = new Map()
  let start = 0, best = 0
  for (let i = 0; i < s.length; i++) {
    start = Math.max(start, (last.get(s[i]) ?? -1) + 1)
    last.set(s[i], i)
    best = Math.max(best, i - start + 1)
  }
  return best
}`,
    cases: cases(
      [['abcaef'], 5],
      [['abba'], 2],
      [[''], 0],
      [['z'], 1],
      [['aaaa'], 1],
      [['abcde'], 5],
      [['pwwkew'], 3],
      [['dvdf'], 3],
    ),
  },
  {
    id: 'intervals',
    title: '整理重叠时段',
    topic: '排序',
    level: '进阶',
    description:
      '给定一组闭区间，每个区间包含起点与终点。合并所有重叠或端点相接的时段，并按起点从小到大返回结果。',
    limits: '区间数量 0 到 5 000，端点为整数，起点不大于终点。',
    params: 'ranges: number[][]',
    returns: 'number[][]',
    hints: ['先按起点排序。', '只需要比较当前区间与已经合并好的最后一个区间。'],
    explanation: '排序后，若当前区间能与末尾区间相交，就取两者更大的终点，否则添加新区间。',
    complexity: '时间 O(n log n)，空间 O(n)',
    solution: `function solve(ranges) {
  const out = []
  for (const [start, end] of ranges.slice().sort((a, b) => a[0] - b[0])) {
    const last = out.at(-1)
    if (last && start <= last[1]) last[1] = Math.max(last[1], end)
    else out.push([start, end])
  }
  return out
}`,
    cases: cases(
      [
        [
          [
            [5, 8],
            [1, 4],
            [3, 6],
          ],
        ],
        [[1, 8]],
      ],
      [
        [
          [
            [1, 2],
            [4, 5],
          ],
        ],
        [
          [1, 2],
          [4, 5],
        ],
      ],
      [[[]], []],
      [[[[1, 2]]], [[1, 2]]],
      [
        [
          [
            [0, 1],
            [1, 2],
          ],
        ],
        [[0, 2]],
      ],
      [
        [
          [
            [1, 9],
            [3, 4],
          ],
        ],
        [[1, 9]],
      ],
      [
        [
          [
            [3, 3],
            [3, 3],
          ],
        ],
        [[3, 3]],
      ],
      [
        [
          [
            [2, 3],
            [-2, 0],
          ],
        ],
        [
          [-2, 0],
          [2, 3],
        ],
      ],
    ),
  },
  {
    id: 'warmer',
    title: '下一个更暖的日子',
    topic: '栈',
    level: '进阶',
    description: '给定一组每日温度，返回每一天还要等几天才会出现更高温度。之后没有更高温度时填 0。',
    limits: '数组长度 0 到 10 000，温度为 -100 到 100 的整数。相同温度不算更高。',
    params: 'temps: number[]',
    returns: 'number[]',
    hints: ['用栈保存仍在等待升温的日期下标。', '新温度高于栈顶温度时，栈顶日期的答案就确定了。'],
    explanation: '保持栈内温度从底到顶非递增。每个下标进栈一次，最多出栈一次。没有被弹出的日期保留默认值 0。',
    complexity: '时间 O(n)，空间 O(n)',
    solution: `function solve(temps) {
  const wait = Array(temps.length).fill(0)
  const stack = []
  for (let i = 0; i < temps.length; i++) {
    while (stack.length && temps[stack.at(-1)] < temps[i]) {
      const j = stack.pop()
      wait[j] = i - j
    }
    stack.push(i)
  }
  return wait
}`,
    cases: cases(
      [[[20, 18, 22, 21]], [2, 1, 0, 0]],
      [[[3, 3, 4]], [2, 1, 0]],
      [[[]], []],
      [[[5]], [0]],
      [[[4, 3, 2]], [0, 0, 0]],
      [[[1, 2, 3]], [1, 1, 0]],
      [[[-2, -1, -3, 0]], [1, 2, 1, 0]],
      [[[5, 2, 3, 4, 6]], [4, 1, 1, 1, 0]],
    ),
  },
  {
    id: 'islands',
    title: '岛屿计数',
    topic: '图搜索',
    level: '进阶',
    description:
      '地图中的 1 表示陆地，0 表示水。上下左右相邻的陆地属于同一座岛。返回岛屿数量，斜对角不算相邻。',
    limits: '输入为矩形二维数组，行列均不超过 100。允许空地图。',
    params: 'grid: number[][]',
    returns: 'number',
    hints: ['找到一块尚未访问的陆地时，岛屿数量加一。', '用栈或队列把这块陆地连通的所有格子标记为已访问。'],
    explanation:
      '逐格扫描。每次遇到陆地就从它出发做迭代深度优先搜索，把连通的格子改为 0，确保每座岛只被统计一次。',
    complexity: '时间 O(mn)，空间 O(mn)',
    solution: `function solve(grid) {
  let count = 0
  for (let i = 0; i < grid.length; i++) {
    for (let j = 0; j < grid[i].length; j++) {
      if (grid[i][j] !== 1) continue
      count++
      const stack = [[i, j]]
      while (stack.length) {
        const [x, y] = stack.pop()
        if (grid[x]?.[y] !== 1) continue
        grid[x][y] = 0
        stack.push([x+1,y], [x-1,y], [x,y+1], [x,y-1])
      }
    }
  }
  return count
}`,
    cases: cases(
      [
        [
          [
            [1, 0],
            [0, 1],
          ],
        ],
        2,
      ],
      [
        [
          [
            [1, 1, 0],
            [0, 1, 0],
          ],
        ],
        1,
      ],
      [[[]], 0],
      [[[[]]], 0],
      [[[[0]]], 0],
      [[[[1]]], 1],
      [[[[1, 0, 1, 0, 1]]], 3],
      [
        [
          [
            [1, 1, 1],
            [1, 0, 1],
            [1, 1, 1],
          ],
        ],
        1,
      ],
    ),
  },
  {
    id: 'coins',
    title: '最少硬币数',
    topic: '动态规划',
    level: '进阶',
    description:
      '每种面额的硬币都可以使用任意次。凑出指定金额 amount 至少需要多少枚硬币？无法凑出时返回 -1。',
    limits: '面额为 1 到 1 000 的整数，面额种类不超过 30。金额为 0 到 5 000 的整数。',
    params: 'coins: number[], amount: number',
    returns: 'number',
    hints: ['用 dp[i] 表示凑出金额 i 所需的最少硬币数。', '最后一枚硬币如果是 c，就从 dp[i - c] 转移。'],
    explanation: '金额 0 的初值为 0，其余为无穷大。按金额递增枚举最后一枚硬币，取全部可行方案中的最小值。',
    complexity: '时间 O(amount × 面额种类数)，空间 O(amount)',
    solution: `function solve(coins, amount) {
  const dp = Array(amount + 1).fill(Infinity)
  dp[0] = 0
  for (let i = 1; i <= amount; i++) {
    for (const c of coins) {
      if (c <= i) dp[i] = Math.min(dp[i], 1 + dp[i - c])
    }
  }
  return Number.isFinite(dp[amount]) ? dp[amount] : -1
}`,
    cases: cases(
      [[[1, 3, 4], 6], 2],
      [[[2], 7], -1],
      [[[], 0], 0],
      [[[], 5], -1],
      [[[1], 13], 13],
      [[[7, 5], 12], 2],
      [[[2, 5], 11], 4],
      [[[2, 3, 7], 28], 4],
    ),
  },
  {
    id: 'edit',
    title: '最少编辑次数',
    topic: '动态规划',
    level: '挑战',
    description: '把字符串 a 变成 b。每次可以插入、删除或替换一个字符。求最少操作次数。',
    limits: '两个字符串均只含小写英文字母，长度各为 0 到 300。',
    params: 'a: string, b: string',
    returns: 'number',
    hints: [
      '把两个字符串的前缀长度作为状态。',
      '若两个前缀末尾字符相同，可沿用去掉末尾字符后的答案。否则在插入、删除、替换中取最小值加一。',
    ],
    explanation:
      'dp[i][j] 表示把 a 的前 i 个字符变成 b 的前 j 个字符的最少操作数。第一行与第一列分别对应全部插入和全部删除。依次填表，右下角就是答案。',
    complexity: '时间 O(mn)，空间 O(mn)',
    solution: `function solve(a, b) {
  const dp = Array.from({length:a.length + 1}, (_, i) =>
    Array.from({length:b.length + 1}, (_, j) => i + j))
  for (let i = 1; i <= a.length; i++) {
    for (let j = 1; j <= b.length; j++) {
      dp[i][j] = a[i-1] === b[j-1] ? dp[i-1][j-1]
        : 1 + Math.min(dp[i-1][j], dp[i][j-1], dp[i-1][j-1])
    }
  }
  return dp[a.length][b.length]
}`,
    cases: cases(
      [['cat', 'cut'], 1],
      [['stone', 'tones'], 2],
      [['', ''], 0],
      [['', 'abc'], 3],
      [['ab', ''], 2],
      [['abc', 'abc'], 0],
      [['kitten', 'sitting'], 3],
      [['a', 'bbb'], 3],
    ),
  },
  {
    id: 'histogram',
    title: '柱状图最大矩形',
    topic: '栈',
    level: '挑战',
    description:
      '一排等宽柱子的宽度都是 1，高度为 heights 中的非负整数。返回能够放在柱状图内、底边与水平轴重合的最大矩形面积。',
    limits: '柱子数量 0 到 10 000，高度为 0 到 10⁵。空图面积为 0。',
    params: 'heights: number[]',
    returns: 'number',
    hints: [
      '假设某根柱子是矩形最矮的柱子，能向左右延伸多远？',
      '维护高度递增的下标栈，遇到较矮的柱子时结算栈顶。最后用高度 0 清空栈。',
    ],
    explanation:
      '弹出柱子时，当前下标是右侧边界，新的栈顶是左侧边界。两者之间的宽度乘以被弹出的高度就是候选面积。相同高度可用更靠右的下标继续计算。',
    complexity: '时间 O(n)，空间 O(n)',
    solution: `function solve(heights) {
  const stack = []
  let best = 0
  for (let i = 0; i <= heights.length; i++) {
    const h = heights[i] ?? 0
    while (stack.length && heights[stack.at(-1)] >= h) {
      const height = heights[stack.pop()]
      const width = i - (stack.at(-1) ?? -1) - 1
      best = Math.max(best, width * height)
    }
    stack.push(i)
  }
  return best
}`,
    cases: cases(
      [[[2, 1, 5, 6, 2, 3]], 10],
      [[[3, 3, 3]], 9],
      [[[]], 0],
      [[[0]], 0],
      [[[5]], 5],
      [[[1, 2, 3, 4]], 6],
      [[[4, 3, 2, 1]], 6],
      [[[2, 0, 2]], 2],
    ),
  },
]
