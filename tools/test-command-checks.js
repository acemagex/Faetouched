// Tests the command checks in .claude/knowledge.json: each must catch its real
// mistakes and leave the look-alikes alone. Run after changing a pattern:
//   node tools/test-command-checks.js
// okf-knowledge strips heredocs before matching, so no case here holds one.
const fs = require('fs');
const path = require('path');

const config = path.join(__dirname, '..', '.claude', 'knowledge.json');
const checks = JSON.parse(fs.readFileSync(config, 'utf8')).commandChecks;

const BS = String.fromCharCode(92); // a backslash, never written literally in cases

const cases = {
  python: {
    hit: ['python3 x.py', 'python3 - <<EOF', 'ls; python3 --version', 'a && python3 x', 'x | python3 -', 'x | python3', 'python3.exe x.py'],
    pass: ['py -3.12 x.py', 'python x.py', 'grep python3 x', 'echo "python3 is absent"', 'node python3.js', 'ls python3'],
  },
  strings: {
    hit: ['strings -n 4 a.class', 'cat a.class | strings', 'x; strings y'],
    pass: ['grep strings x', 'ls strings.txt', 'echo strings'],
  },
  'find-root': {
    hit: ['find / -name x', 'ls; find / -maxdepth 6', 'find /', 'find /c -name x'],
    pass: ['find /c/Users -name x', 'find . -name x', 'find knowledge -type f'],
  },
  'git-sweep': {
    hit: [
      'git add -A',
      'git add .',
      'git add --all',
      'git add -A; git status',
      'git -C "$R" add -A && git commit -F m',
      'git -C /d/x add -A',
      '& $git add -A 2>$null',
      'git add -A 2>&1 | Out-Null',
      'git commit -am "x"',
      'git commit -a -m "x"',
      'git -C /d/x commit -q -a',
      'git add -A .',
      'git add --all .',
      'git commit --all',
    ],
    pass: [
      'git add knowledge/log.md',
      'git add -A minecraft/config',
      'git add ./tools/x.ps1',
      'git add -- knowledge/log.md',
      'git commit -m "git add -A is bad"',
      'git commit -F msg.txt',
      'git commit --amend',
      'git commit -q -F "$S/m.txt"',
      'git diff --stat -- .',
      'git add -- .',
    ],
  },
  'content-roundtrip': {
    hit: [
      '(Get-Content a.md -Raw) -replace "x","y" | Set-Content a.md',
      '$c = Get-Content a -Raw; $c | Set-Content a',
      '(get-content a.md -raw) -replace "x","y" | set-content a.md',
    ],
    pass: [
      'Get-Content a.md -Raw',
      'Get-Content a -TotalCount 3 | Set-Content b',
      'Set-Content a "x"',
      'grep -n "Get-Content -Raw | Set-Content" knowledge/lessons.md',
      'git commit -m "never Get-Content -Raw | Set-Content"',
      '$t = Get-Content a -Raw; $t -split "x" | Select-String -Pattern "Set-Content"',
      '$j = (Get-Content m.json -Raw | ConvertFrom-Json); $rows | Set-Content out.txt',
    ],
  },
  'unzip-class-glob': {
    hit: [
      "unzip -p a.jar '*.class' | wc -c",
      "unzip -p a.jar '*/*.class'",
      'unzip -p "$J" "*.class"',
      "for j in *.jar; do if unzip -p \"$j\" '*.class' | grep x; then echo y; fi; done",
    ],
    pass: [
      'unzip -p a.jar a/B.class | grep x',
      'unzip -p a.jar a/B.class | grep "*x.class"',
      "unzip -l a.jar '*.class'",
      "unzip -p a.jar '*.json'",
      "unzip -p a.jar 'a/b/*.class'",
      'grep "unzip -p jar *.class" knowledge/lessons.md',
    ],
  },
  'mod-meta-offline': {
    hit: [
      'powershell -ExecutionPolicy Bypass -File tools\\mod-meta.ps1 -Offline',
      'powershell -File "$r\\tools\\mod-meta.ps1" -Offline | Select-Object -Last 2',
      '.\\tools\\mod-meta.ps1 -Offline',
      '& "$r\\tools\\mod-meta.ps1" -Offline',
      '.\\tools\\mod-meta.ps1 -offline',
    ],
    pass: [
      'powershell -File tools\\mod-meta.ps1',
      "L='- Never run `tools\\mod-meta.ps1 -Offline` on it'",
      'git commit -m "never run mod-meta.ps1 -Offline"',
      'grep -c "mod-meta.ps1 -Offline" knowledge/lessons.md',
    ],
  },
  'cat-no-input': {
    hit: ['cat > /tmp/x', 'cat >> "$F" 2>/dev/null; ls', 'a && cat > f', 'cat > f 2>/dev/null\nnode x'],
    pass: ['cat > f <<EOF', "cat > f <<'EOF'", 'cat a.txt > b.txt', 'cat a.txt', 'echo x | cat > f'],
  },
  cd: {
    hit: ['cd /c/x', 'cd "$R" && ls', 'a; cd knowledge'],
    pass: ['abcd /x', 'echo cd', 'ls cd'],
  },
  tmpdir: {
    hit: [
      'mkdir -p "$TMPDIR/agri"',
      'cd $TMPDIR && ls',
      'node x.js > ${TMPDIR}/out.txt',
      'ls; cp a "$TMPDIR"',
      'node x.js > $TEMP/out.txt',
      'git log >> "$TEMP/log.txt"',
      'node x.js 2>/tmp/err.txt',
      'curl -s -o /tmp/page.html https://example.org',
      'mkdir -p /tmp/agri && ls',
      'mkdir -p "${TEMP}/x"',
      'cp a.jar /tmp/',
      'ls; mv out.txt "$TEMP/out.txt"',
      'cp -r a b /tmp',
      'node x.js | tee /tmp/x.log',
      'sort -o $TMP/s.txt a.txt',
    ],
    pass: [
      'echo TMPDIR',
      'ls $TMPDIR_X',
      'grep -n TMPDIR tools/agy.js',
      'S=/c/Users/x/scratchpad; ls $S',
      'S=/c/Users/x/scratchpad; mkdir -p "$S/cmdchecks" && node x.js > "$S/tmp/out.txt"',
      'cat $TEMP/x',
      'ls /tmp',
      'cp $TEMP/x.txt knowledge/',
      'cp /tmp/a.txt .',
      'grep -n x /tmp/a.log > out.txt',
      'node x.js > "$S/out.txt"; ls /tmp',
      'echo $TEMPLATE > a.txt',
      'mkdir -p minecraft/tmp',
      'mv a /c/x/tmp/b',
    ],
  },
  'gh-search-code': {
    hit: ['gh search code "x" --repo a/b', 'ls; gh search code foo', 'cd x && gh  search  code y'],
    pass: ['gh search repos agricraft', 'gh api repos/a/b', 'echo gh search code', 'gh search codes'],
  },
  'commit-m-quotes': {
    hit: [
      `git commit -m 'Add "x" check'`,
      'git -C $r commit -q -m "say \\"hi\\""',
      'git commit -m "say `"hi`""',
      `ls; git commit -m 'B-038: "triage"'`,
      `if ($?) { git commit -m 'a "b"' }`,
    ],
    pass: [
      "git commit -m 'plain words'",
      'git commit -m "no quotes here"',
      'git commit -F m.txt',
      `git log --grep '"x"'`,
      `git commit -F m.txt; Write-Output 'done "x"'`,
      `git commit -F m.txt\ngit tag -m 'a"b' v1`,
      `git commit -F m.txt\r\ngit tag -m 'a"b' v1`,
    ],
  },
  'git-push': {
    hit: ['git push', 'git push origin main', 'x; git push', 'git -C D:/Modding/claude-mods push', 'if ($?) { git push origin main }'],
    pass: ['git log --grep push', 'echo "git push"', 'git commit -m "push it"', 'git pushd', 'git remote get-url origin'],
  },
  'json-pipe': {
    hit: [
      'Get-Content a.json -Raw | ConvertFrom-Json | ForEach-Object { $_.id }',
      '$t | convertfrom-json | Select-Object -First 1',
      'Get-Content a -Raw | ConvertFrom-Json -Depth 5 | % { $_ }',
    ],
    pass: [
      '(Get-Content a.json -Raw | ConvertFrom-Json) | ForEach-Object { $_.id }',
      '$j = Get-Content a.json -Raw | ConvertFrom-Json',
      '$j = (Get-Content a -Raw | ConvertFrom-Json -Depth 5); $j | Select-Object -First 1',
    ],
  },
  'sed-crlf': {
    hit: [
      "sed -i 's/a/b/' minecraft/config/twilightforest-common.toml",
      'sed -i.bak "s/x/y/" "$R/minecraft/config/a.toml"',
      "ls; sed -Ei 's/a/b/' /c/x/Faetouched/minecraft/config/b.json5",
    ],
    pass: [
      "sed -n '1,5p' minecraft/config/a.toml",
      "sed -i 's/a/b/' knowledge/now.md",
      "grep -n x minecraft/config/a.toml | sed 's/a/b/'",
      "sed -i 's/a/b/' knowledge/now.md && git diff minecraft/config/x",
    ],
  },
  'headless-eula': {
    hit: ['node tools/headless-test.js run --accept-eula --flat', 'node tools/headless-test.js run --flat --accept-eula', 'cd x && node ../tools/headless-test run --test-world C1 --accept-eula'],
    pass: ['node tools/headless-test.js run --flat --test-world C1', 'node tools/headless-test.js run --flat; echo --accept-eula', 'grep accept-eula tools/headless-test.js'],
  },
  npx: {
    hit: ['npx tsc --noEmit', 'cd x && npx vite build', 'ls; npx -y prettier .'],
    pass: ['npx --no-install tsc', 'node node_modules/typescript/bin/tsc', 'echo npx tsc', 'grep npx x'],
  },
  mklink: {
    hit: ['cmd //c mklink /J a b', 'cmd /c mklink /J "a" "b"', 'ls; cmd.exe //c mklink /D a b'],
    pass: ['New-Item -ItemType Junction -Path a -Target b', 'echo cmd //c mklink', 'grep mklink lessons.md'],
  },
  // Backslashes built from a char code: written literally they are what the
  // check is about, and the tools have changed them in this file before.
  'node-e-backslash': {
    hit: [
      `node -e 'console.log("a${BS}${BS}b")'`,
      `cd x && node -e "const p = 'tools${BS}${BS}claude.ps1'"`,
      `node -p 'x.replace(/${BS}r/g, "")'`,
      `ls; node --eval 'const t = "${BS}f"'`,
      `node -e 'const a = 1;\nconst b = "c:${BS}${BS}x";'`,
    ],
    pass: [
      `node -e 'console.log(1)'`,
      `node tools/x.js "a${BS}${BS}b"`,
      `node -e 'require("fs")'; ls C:${BS}${BS}x`,
      `node -e 'console.log(String.fromCharCode(92))'`,
      `grep -n node -e 'x${BS}${BS}y' f`,
    ],
  },
  'agy-slash-msys': {
    hit: [
      `agy -p "/usage"`,
      `/c/Users/Ace/AppData/Local/agy/bin/agy.exe -p "/usage" 2>&1 | head -40`,
      `cd x && agy.exe --print '/quota'`,
      `timeout 30 agy -i /credits`,
      `agy --output-format json -p "/usage"`,
      `agy --model x -p "/quota"`,
      `agy --print="/usage"`,
    ],
    pass: [
      `MSYS_NO_PATHCONV=1 agy -p "/usage"`,
      `agy -p "list the rule files" --model x`,
      `agy --help | grep usage`,
      `node tools/agy.js run scout brief.md`,
      `agy --output-format json -p "summarise /docs"`,
      `MSYS_NO_PATHCONV=1 agy --model x -p "/quota"`,
      `which agy && mkdir -p /c/Users/Ace/x`,
      `agy --version; ls -p /c/`,
      `ls ~/AppData/Local/agy && mkdir -p /c/x`,
      `command -v agy\nmkdir -p /tmp/x`,
      `grep -n "agy" knowledge/playbooks/model-routing.md | grep -i "/usage"`,
      `echo "agy 1.5.15" && sed -i "/x/d" f`,
    ],
  },
  'node-e-paths': {
    hit: [
      `node -e "require('fs').readFileSync('/c/Users/Ace/x.txt')"`,
      `node -e 'console.log(require("/d/Modding/x.json"))'`,
      `ls; node -p "require('fs').existsSync('/c/Program Files')"`,
    ],
    pass: [
      'node -e "console.log(process.argv[1])" /c/Users/Ace/x.txt',
      `node -e "x.replace(/a/g, '')"`,
      `node -e "require('fs').readFileSync('C:/Users/Ace/x.txt')"`,
      'node tools/jar.js grep x /c/Users/a',
    ],
  },
  'commit-path': {
    hit: [
      'git commit -F m.txt -- knowledge/backlog.md',
      'git -C "$R" commit -q -F "$S/m.txt" -- knowledge/now.md',
      'git commit -m "x" -- a b',
      'if ($?) { git commit -F m -- a }',
      'GIT_INDEX_FILE=x git commit -- p',
      'x\ngit commit -F m -- a',
      'git commit -m "x" knowledge/backlog.md',
      'git commit -q -m "line1\n\nCo-Authored-By: C <n@a>" -- knowledge/backlog.md',
      'git commit -m "a\nb" knowledge/backlog.md',
      'git commit -F m.txt knowledge/now.md',
      'git commit -m x a.md',
      "git commit -m 'x' -q knowledge/log.md",
      'git commit --message="x" k.md',
      'git commit --message "x" k.md',
      'git commit -qm "x" k.md',
      'git commit --amend --no-edit knowledge/now.md',
      'git -C "$R" commit -q -m "x" knowledge/backlog.md',
    ],
    pass: [
      'git commit -F m.txt',
      'git commit -m "a -- b"',
      'git commit -F m.txt && git reset -q -- knowledge/now.md',
      'git commit -F m; git diff -- a',
      'GIT_INDEX_FILE="$S/i" git commit -q -F "$S/m.txt"',
      'git commit -q -F m.txt\ngit log -1 --stat -- knowledge',
      'git commit -q -F m.txt\r\ngit log -1 --stat -- knowledge',
      'git diff --cached -- knowledge/now.md',
      'git reset -q -- knowledge/now.md',
      'git commit -m "x"',
      'git commit -m x',
      'git commit -q -m "a\n\nb"',
      'git commit --amend --no-edit',
      'git commit -m "x" 2>&1',
      'git commit -F m.txt 2>$null',
      'git commit -m $msg',
      'git commit --author "A B <a@b>" -m x',
      'git commit -m "x" | Out-Null',
      'git commit -C HEAD --reset-author',
      'git commit -m "x"\ngit log -1 -- knowledge',
      'git commit -q -m "a\n\nb" && git reset -q -- knowledge/backlog.md',
      'git commit -t tmpl.txt',
      'git commit -m "fix: knowledge/backlog.md claim"',
    ],
  },
  'checker-pipe': {
    hit: [
      'powershell -File tools\\check-knowledge.ps1 | tail -1 && git commit -F m',
      'powershell -File tools/check-knowledge.ps1 2>&1 | tail -3',
      '& .\\tools\\check-knowledge.ps1 | Select-Object -Last 5',
      '$out = & powershell -File tools\\check-knowledge.ps1 2>&1 | Select-Object -Last 3',
      'powershell -File tools/check-knowledge.ps1 2>$null | tail -1',
    ],
    pass: [
      '$out = & powershell -File tools\\check-knowledge.ps1 2>&1; $t = $out | ForEach-Object { $_.ToString() }',
      'out=$(powershell -File tools/check-knowledge.ps1 2>&1)\necho "$out" | tail -3',
      '$out = powershell -File tools\\check-knowledge.ps1 2>&1\r\n$out | Select-Object -Last 3',
      'out=$(powershell -File tools/check-knowledge.ps1 2>&1); echo "exit $?"',
      'powershell -File tools/check-knowledge.ps1',
      'grep -n check-knowledge.ps1 CLAUDE.md | head',
      'powershell -File tools/check-knowledge.ps1 || echo failed',
    ],
  },
  'select-string-i': {
    hit: ['Select-String -Path a.txt -Pattern foo -i', 'Get-Content x | Select-String -i "bar"', 'Select-String foo b.txt -i'],
    pass: ['Select-String -Path a.txt -Pattern foo', 'Select-String -Pattern x -Include *.md', 'grep -i foo a.txt', 'Select-String x a.txt | Select-Object -First 3'],
  },
  'select-string-folder-glob': {
    hit: ['Select-String -Path reference\\dumps\\* -Pattern x', 'Select-String -Path "reference/dumps/*" -Pattern x', 'Select-String -Path dumps\\*'],
    pass: ['Select-String -Path reference\\dumps\\*.txt -Pattern x', 'Select-String -Path a.txt -Pattern x', 'ls reference\\dumps\\*'],
  },
  'heredoc-script': {
    hit: ["cat > $S/fix.js <<'EOF'", 'cat > "$S/a.json" <<EOF', "x; cat >> t.ps1 <<'X'", 'cat >$S/b.mjs << EOF'],
    pass: ["cat > $S/msg.txt <<'EOF'", 'cat > f <<EOF', 'cat a.js', 'node x.js', 'cat a.js > b.js'],
  },
  'cd-task-folder': {
    hit: [
      'cd "C:/Users/Ace/AppData/Roaming/PrismLauncher/instances/Faetouched/.tasks/B-103" && git status',
      'cd .tasks/B-990',
      'x=1; cd $M/.tasks/B-103/tools',
      'cd .claude/worktrees/B-062 && ls',
      'Set-Location "C:\\repo\\.tasks\\B-103"',
      'set-location C:\\repo\\.claude\\worktrees\\mod-audit-e6fc38',
      'pushd .tasks/B-103',
    ],
    pass: [
      'cd "C:/Users/Ace/AppData/Roaming/PrismLauncher/instances/Faetouched" && pwd',
      'git -C .tasks/B-103 status',
      'node .tasks/B-103/tools/task.js new B-990',
      'cd minecraft/config/chunky/tasks',
      'ls .tasks/',
      'cd .tasksfoo',
    ],
  },
  'grep-worktrees': {
    hit: [
      'grep -rln "CLAUDE\\.md" "$R/tools" "$R/.claude" "$R/.githooks"',
      'grep -r x .claude',
      'grep -rn foo .claude/ | head',
      'ls; grep -R x ./.claude',
      'grep --recursive x .claude',
    ],
    pass: [
      'grep -rn x .claude/rules',
      'grep -rn x --exclude-dir=worktrees .claude',
      'grep -n x .claude/knowledge.json',
      'grep -r x knowledge',
      'grep -n x "$R"/.claude/*.json',
    ],
  },
  'tar-drive': {
    hit: [
      'tar -xf C:/Users/Ace/x.tar -C out',
      'tar -cf out.tar "C:/a/b"',
      'cd x; tar -xf c:\\tmp\\a.tar',
      'git archive HEAD | tar -x -C C:/tmp/x',
    ],
    pass: [
      'tar -xf x.tar -C out',
      'tar --force-local -xf C:/a/x.tar',
      'tar -xf /c/Users/Ace/x.tar',
      'grep tar C:/x',
    ],
  },
  'private-index-refresh': {
    hit: [
      'GIT_INDEX_FILE="$S/i" git status',
      'GIT_INDEX_FILE=x git --no-optional-locks status --short',
      'GIT_OPTIONAL_LOCKS=0 GIT_INDEX_FILE="$S/i" git status',
      'GIT_INDEX_FILE=x git diff --stat',
      'GIT_INDEX_FILE="$S/i" git -C "$W" diff -- knowledge/now.md',
      'env GIT_INDEX_FILE=x git diff',
      'export GIT_INDEX_FILE="$S/i"; git read-tree HEAD; git status',
      'export GIT_INDEX_FILE="$S/i"\ngit --no-optional-locks diff knowledge/now.md',
      '$env:GIT_INDEX_FILE = "$S/i"; git status',
      '$Env:GIT_INDEX_FILE="$S/i"\r\n& git -C $wt diff --stat',
    ],
    pass: [
      'GIT_INDEX_FILE="$S/i" git diff --cached --stat',
      'GIT_INDEX_FILE=x git diff --stat --staged',
      'GIT_INDEX_FILE="$S/i" git show :knowledge/now.md',
      'GIT_INDEX_FILE="$S/i" git ls-files -s knowledge',
      '$env:GIT_INDEX_FILE = "$S/i"; git diff --cached; git ls-files -s',
      'git status --short',
      'git diff -- knowledge/now.md',
      'GIT_INDEX_FILE="$S/i" git read-tree HEAD && git status',
      'export GIT_INDEX_FILE="$S/i"; git diff --cached; unset GIT_INDEX_FILE; git status',
      '$env:GIT_INDEX_FILE = $null; git status',
      'grep -n "GIT_INDEX_FILE" knowledge/playbooks/git-basics.md; git status',
      'GIT_INDEX_FILE=x git diff-index --cached HEAD',
      'GIT_INDEX_FILE="$S/i" git diff-files --stat',
      'GIT_INDEX_FILE="$S/i" git diff-index HEAD --stat',
    ],
  },
  'ps-var-colon': {
    hit: [
      'Write-Output "$c: x"',
      'Write-Output "x $name:"',
      'if (-not $f) { "$c: not found" }',
      "$a = 'b'; Write-Output \"see $c2: done\"",
      'Write-Output "a `"q`" $c:, b"',
    ],
    pass: [
      'Write-Output "${c}: x"',
      'Write-Output "$p : $x"',
      'Write-Output "$env:PATH"',
      'Write-Output "$script:x"',
      "Write-Output '$c: x'",
      '[IO.File]::ReadAllText($p)',
      'Write-Output "$($c): x"',
      'Write-Output "`$c: x"',
      "Write-Output 'say \"' + $c + ': x'",
      'Write-Output "a"; $h = @{ x = 1 }; $h.x',
    ],
  },
  'git-c-output': {
    hit: [
      'git -C "$R" archive -o tree.tar HEAD',
      'git -C /c/x archive HEAD -o out/tree.tar',
      'git -C $wt diff --output=d.patch',
      'git -C x diff --stat --output d.txt',
      'git -C x format-patch -o patches HEAD~2',
      'ls; git -C "C:/x y" archive --format=tar -o "tree.tar" HEAD',
      '& git -C $r archive -o ..\\t.tar HEAD',
      'git -c core.quotepath=off -C x archive -o t.tar HEAD',
      'git --no-pager -C x diff --output=d.txt',
    ],
    pass: [
      'git -C "$R" archive -o C:/Users/Ace/scratch/tree.tar HEAD',
      'git -C x archive -o /c/Users/Ace/scratch/tree.tar HEAD',
      'git -C x archive -o "$HOME/tree.tar" HEAD',
      'git -C x archive -o "$S/tree.tar" HEAD',
      'git -C x diff --output="C:/x/d.patch"',
      'git -C x archive --format=tar HEAD | tar -x -C out',
      'git archive -o tree.tar HEAD',
      'git -C x grep -o foo -- knowledge',
      'git -C x ls-files -o --exclude-standard',
      'git -C x log --oneline -5 > out.txt',
      'git -C x archive -o $env:TEMP\\t.tar HEAD',
      "git -C $r archive -o (Join-Path $S 't.tar') HEAD",
      'git --no-pager diff -C -M --stat --output=d.txt',
      'git log -C --output=x.txt',
    ],
  },
  'task-merge': {
    hit: [
      'git merge --ff-only task/B-048',
      'git merge --no-edit task/B-048',
      'git -C "$R" merge task/B-048',
      'git cherry-pick task/B-048~2',
      'git reset --hard task/B-048',
      'git checkout task/B-048 -- tools/x.js',
      'git restore --source=task/B-048 tools/x.js',
      'git update-ref refs/heads/main abc123',
      'git -C x update-ref refs/heads/main task/B-048',
      'git checkout -B main task/B-048',
      'git switch -C main x',
      'git branch -f main x',
      'cd x; git pull . task/B-048',
      'git merge "task/B-048"',
      "git merge 'task/B-048'",
      'git reset --hard "task/B-048"',
      'git checkout "task/B-048" -- tools/x.js',
      'git cherry-pick "task/B-048"',
      'git restore --source "task/B-048" x',
      'git -C "C:/x y" merge "task/B-048"',
      '& git merge "task/B-048"',
      'git update-ref "refs/heads/main" abc',
      "git update-ref 'refs/heads/main' abc",
      'git merge `\ntask/B-048',
      'git merge \\\ntask/B-048',
      'git -C x \\\nmerge task/B-048',
      'git merge `\r\n  task/B-048',
    ],
    pass: [
      'node tools/task.js gh-pr 48',
      'git merge --no-edit main',
      'git -C .tasks/B-048 merge main',
      'git -C .claude/worktrees/B-048 merge main',
      'git log --oneline main..task/B-048',
      'git diff main task/B-048',
      'git show task/B-048:tools/x.js',
      'git update-ref refs/heads/task/B-048 abc',
      'git branch -d task/B-048',
      'git rev-parse task/B-048',
      'git checkout main',
      'git merge-base --is-ancestor main task/B-048',
      'git merge-tree --write-tree main task/B-048',
      'git checkout-index -a --prefix=task/x/',
      'git branch --force main-old x',
      'git -C wt merge --no-edit -m "Merge main into task/B-048" main',
      'git update-ref refs/heads/main-old abc',
      'git checkout main\ngit log --oneline main..task/B-048',
      'git merge --abort\ngit diff main task/B-048',
      'git reset -q -- now.md\ngit show task/B-048:now.md',
      'git -C wt merge --message="Merge main into task/B-048" main',
      'git update-ref refs/heads/main.bak abc',
      'git branch -f main.bak x',
    ],
  },
};

let wrong = 0;
let ran = 0;
for (const [id, { hit, pass }] of Object.entries(cases)) {
  const check = checks.find((c) => c.id === id);
  if (!check) {
    console.log(`no check named ${id}`);
    wrong++;
    continue;
  }
  if (id === 'find-root' && JSON.stringify(check.tools) !== '["Bash"]') {
    console.log('find-root must be Bash only: in PowerShell `find` is Windows find.exe (`find /c /v`)');
    wrong++;
  }
  const re = new RegExp(check.pattern, check.ignoreCase ? 'i' : '');
  for (const text of hit) {
    ran++;
    if (!re.test(text)) {
      console.log(`${id} missed: ${text}`);
      wrong++;
    }
  }
  for (const text of pass) {
    ran++;
    if (re.test(text)) {
      console.log(`${id} wrongly hit: ${text}`);
      wrong++;
    }
  }
}
for (const c of checks) {
  if (!(c.id in cases)) {
    console.log(`no cases for ${c.id}`);
    wrong++;
  }
}
console.log(wrong ? `${wrong} wrong of ${ran}` : `command checks OK (${ran} cases, ${checks.length} checks)`);
process.exit(wrong ? 1 : 0);
