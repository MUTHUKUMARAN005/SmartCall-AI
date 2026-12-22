// Silent content checks. Report only file paths so a match cannot leak a value.
const {execFileSync}=require('node:child_process')
const fs=require('node:fs')
const candidates=execFileSync('git',['ls-files','--cached','--others','--exclude-standard','-z'])
  .toString().split('\0').filter(Boolean)
const dist=fs.readdirSync('frontend/dist/assets').map(n=>'frontend/dist/assets/'+n)
const patterns=[/AIza[\w-]{35}/,/-----BEGIN (?:RSA |EC )?PRIVATE KEY-----/,
  /(?:APP_PIN|GEMINI_API_KEY|DB_PASSWORD)\s*=\s*["']?[A-Za-z0-9_-]{4,}/,
  /postgres(?:ql)?:\/\/[^/\s]+:[^/\s]+@/]
for(const file of [...candidates,...dist]){
  const contents=fs.readFileSync(file,'utf8')
  const hit=patterns.some(re=>re.test(contents))||
    (dist.includes(file)&&/GEMINI_API_KEY|APP_PIN|DB_PASSWORD|generativelanguage\.googleapis/.test(contents))
  if(hit){console.error('Review '+file);process.exitCode=1}
}
console.log('Checked '+candidates.length+' Git candidates and '+dist.length+' production assets')
