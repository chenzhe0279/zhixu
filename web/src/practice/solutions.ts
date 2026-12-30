export const pythonSolutions: Record<string, string> = {
  pair: `def solve(nums, target):
    seen = {}
    for i, x in enumerate(nums):
        if target - x in seen:
            return [seen[target - x], i]
        seen[x] = i
    return []`,
  balance: `def solve(nums):
    total, left = sum(nums), 0
    for i, x in enumerate(nums):
        if left == total - left - x:
            return i
        left += x
    return -1`,
  rotate: `def solve(nums, k):
    if not nums:
        return []
    cut = len(nums) - k % len(nums)
    return nums[cut:] + nums[:cut]`,
  unique: `def solve(s):
    from collections import Counter
    counts = Counter(s)
    for i, ch in enumerate(s):
        if counts[ch] == 1:
            return i
    return -1`,
  mirror: `def solve(s):
    left, right = 0, len(s) - 1
    while left < right:
        if not s[left].isalnum():
            left += 1
        elif not s[right].isalnum():
            right -= 1
        elif s[left].lower() != s[right].lower():
            return False
        else:
            left += 1
            right -= 1
    return True`,
  merge: `def solve(a, b):
    i = j = 0
    out = []
    while i < len(a) and j < len(b):
        if a[i] <= b[j]:
            out.append(a[i])
            i += 1
        else:
            out.append(b[j])
            j += 1
    return out + a[i:] + b[j:]`,
  brackets: `def solve(s):
    pairs = {"(": ")", "[": "]", "{": "}"}
    stack = []
    for ch in s:
        if ch in pairs:
            stack.append(pairs[ch])
        elif not stack or stack.pop() != ch:
            return False
    return not stack`,
  lower: `def solve(nums, target):
    lo, hi = 0, len(nums)
    while lo < hi:
        mid = (lo + hi) // 2
        if nums[mid] < target:
            lo = mid + 1
        else:
            hi = mid
    return lo`,
  stairs: `def solve(n):
    a = b = 1
    for _ in range(2, n + 1):
        a, b = b, a + b
    return b`,
  window: `def solve(s):
    last = {}
    start = best = 0
    for i, ch in enumerate(s):
        start = max(start, last.get(ch, -1) + 1)
        last[ch] = i
        best = max(best, i - start + 1)
    return best`,
  intervals: `def solve(ranges):
    out = []
    for start, end in sorted(ranges):
        if out and start <= out[-1][1]:
            out[-1][1] = max(out[-1][1], end)
        else:
            out.append([start, end])
    return out`,
  warmer: `def solve(temps):
    wait = [0] * len(temps)
    stack = []
    for i, temp in enumerate(temps):
        while stack and temps[stack[-1]] < temp:
            j = stack.pop()
            wait[j] = i - j
        stack.append(i)
    return wait`,
  islands: `def solve(grid):
    count = 0
    for i, row in enumerate(grid):
        for j in range(len(row)):
            if grid[i][j] != 1:
                continue
            count += 1
            stack = [(i, j)]
            while stack:
                x, y = stack.pop()
                if not (0 <= x < len(grid) and 0 <= y < len(grid[x])):
                    continue
                if grid[x][y] == 0:
                    continue
                grid[x][y] = 0
                stack.extend([(x+1,y), (x-1,y), (x,y+1), (x,y-1)])
    return count`,
  coins: `def solve(coins, amount):
    dp = [amount + 1] * (amount + 1)
    dp[0] = 0
    for i in range(1, amount + 1):
        for c in coins:
            if c <= i:
                dp[i] = min(dp[i], dp[i-c] + 1)
    return dp[amount] if dp[amount] <= amount else -1`,
  edit: `def solve(a, b):
    dp = [[i+j for j in range(len(b)+1)] for i in range(len(a)+1)]
    for i in range(1, len(a)+1):
        for j in range(1, len(b)+1):
            if a[i-1] == b[j-1]:
                dp[i][j] = dp[i-1][j-1]
            else:
                dp[i][j] = min(dp[i-1][j], dp[i][j-1], dp[i-1][j-1]) + 1
    return dp[-1][-1]`,
  histogram: `def solve(heights):
    stack = []
    best = 0
    for i, h in enumerate(heights + [0]):
        while stack and heights[stack[-1]] >= h:
            height = heights[stack.pop()]
            left = stack[-1] if stack else -1
            best = max(best, height * (i - left - 1))
        stack.append(i)
    return best`,
}
export const javaSolutions: Record<string, string> = {
  pair: `    Map<Integer, Integer> seen = new HashMap<>();
    for (int i = 0; i < nums.length; i++) {
      int need = target - nums[i];
      if (seen.containsKey(need)) return new int[]{seen.get(need), i};
      seen.put(nums[i], i);
    }
    return new int[0];`,
  balance: `    int total = 0, left = 0;
    for (int x : nums) total += x;
    for (int i = 0; i < nums.length; i++) {
      if (left == total - left - nums[i]) return i;
      left += nums[i];
    }
    return -1;`,
  rotate: `    int n = nums.length;
    int[] out = new int[n];
    for (int i = 0; i < n; i++) out[(i + k) % n] = nums[i];
    return out;`,
  unique: `    int[] count = new int[26];
    for (int i = 0; i < s.length(); i++) count[s.charAt(i) - 'a']++;
    for (int i = 0; i < s.length(); i++) {
      if (count[s.charAt(i) - 'a'] == 1) return i;
    }
    return -1;`,
  mirror: `    int l = 0, r = s.length() - 1;
    while (l < r) {
      char a = s.charAt(l), b = s.charAt(r);
      if (!Character.isLetterOrDigit(a)) { l++; continue; }
      if (!Character.isLetterOrDigit(b)) { r--; continue; }
      if (Character.toLowerCase(a) != Character.toLowerCase(b)) return false;
      l++;
      r--;
    }
    return true;`,
  merge: `    int[] out = new int[a.length + b.length];
    int i = 0, j = 0;
    for (int k = 0; k < out.length; k++) {
      if (j == b.length || (i < a.length && a[i] <= b[j])) out[k] = a[i++];
      else out[k] = b[j++];
    }
    return out;`,
  brackets: `    char[] stack = new char[s.length()];
    int size = 0;
    for (int i = 0; i < s.length(); i++) {
      char ch = s.charAt(i);
      if (ch == '(') stack[size++] = ')';
      else if (ch == '[') stack[size++] = ']';
      else if (ch == '{') stack[size++] = '}';
      else if (size == 0 || stack[--size] != ch) return false;
    }
    return size == 0;`,
  lower: `    int lo = 0, hi = nums.length;
    while (lo < hi) {
      int mid = lo + (hi - lo) / 2;
      if (nums[mid] < target) lo = mid + 1;
      else hi = mid;
    }
    return lo;`,
  stairs: `    int a = 1, b = 1;
    for (int i = 2; i <= n; i++) {
      int next = a + b;
      a = b;
      b = next;
    }
    return b;`,
  window: `    int[] last = new int[26];
    int start = 0, best = 0;
    for (int i = 0; i < s.length(); i++) {
      int pos = s.charAt(i) - 'a';
      start = Math.max(start, last[pos]);
      last[pos] = i + 1;
      best = Math.max(best, i - start + 1);
    }
    return best;`,
  intervals: `    Arrays.sort(ranges, (a, b) -> Integer.compare(a[0], b[0]));
    int[][] out = new int[ranges.length][2];
    int size = 0;
    for (int[] range : ranges) {
      if (size > 0 && range[0] <= out[size - 1][1]) {
        out[size - 1][1] = Math.max(out[size - 1][1], range[1]);
      } else {
        out[size++] = range;
      }
    }
    return Arrays.copyOf(out, size);`,
  warmer: `    int[] wait = new int[temps.length];
    int[] stack = new int[temps.length];
    int size = 0;
    for (int i = 0; i < temps.length; i++) {
      while (size > 0 && temps[stack[size - 1]] < temps[i]) {
        int j = stack[--size];
        wait[j] = i - j;
      }
      stack[size++] = i;
    }
    return wait;`,
  islands: `    int count = 0;
    for (int i = 0; i < grid.length; i++) {
      for (int j = 0; j < grid[i].length; j++) {
        if (grid[i][j] == 0) continue;
        count++;
        ArrayDeque<int[]> stack = new ArrayDeque<>();
        stack.push(new int[]{i, j});
        while (!stack.isEmpty()) {
          int[] p = stack.pop();
          int x = p[0], y = p[1];
          if (x < 0 || x >= grid.length || y < 0 || y >= grid[x].length || grid[x][y] == 0) continue;
          grid[x][y] = 0;
          stack.push(new int[]{x+1,y});
          stack.push(new int[]{x-1,y});
          stack.push(new int[]{x,y+1});
          stack.push(new int[]{x,y-1});
        }
      }
    }
    return count;`,
  coins: `    int[] dp = new int[amount + 1];
    Arrays.fill(dp, amount + 1);
    dp[0] = 0;
    for (int i = 1; i <= amount; i++) {
      for (int c : coins) {
        if (c <= i) dp[i] = Math.min(dp[i], dp[i - c] + 1);
      }
    }
    return dp[amount] > amount ? -1 : dp[amount];`,
  edit: `    int m = a.length(), n = b.length();
    int[][] dp = new int[m+1][n+1];
    for (int i = 0; i <= m; i++) dp[i][0] = i;
    for (int j = 0; j <= n; j++) dp[0][j] = j;
    for (int i = 1; i <= m; i++) {
      for (int j = 1; j <= n; j++) {
        if (a.charAt(i-1) == b.charAt(j-1)) dp[i][j] = dp[i-1][j-1];
        else dp[i][j] = 1 + Math.min(dp[i-1][j-1], Math.min(dp[i-1][j], dp[i][j-1]));
      }
    }
    return dp[m][n];`,
  histogram: `    int[] stack = new int[heights.length + 1];
    int size = 0, best = 0;
    for (int i = 0; i <= heights.length; i++) {
      int h = i < heights.length ? heights[i] : 0;
      while (size > 0 && heights[stack[size-1]] >= h) {
        int height = heights[stack[--size]];
        int left = size == 0 ? -1 : stack[size-1];
        best = Math.max(best, height * (i - left - 1));
      }
      stack[size++] = i;
    }
    return best;`,
}
