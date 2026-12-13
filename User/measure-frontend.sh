#!/usr/bin/env bash
# Run from the frontend project folder (Billing-Software/User) with Git Bash / WSL / macOS / Linux.
#   bash measure-frontend.sh before
# The backend does not need to be running for the bundle numbers or the /login Lighthouse run.
set -euo pipefail
LABEL="${1:-baseline}"
OUT="$(pwd)/baseline-results"; mkdir -p "$OUT"

echo "== 1/3 production build =="
npm run build 2>&1 | tee "$OUT/$LABEL-build.txt"

echo "== 2/3 bundle size summary =="
node -e '
const fs=require("fs"),path=require("path");
const walk=d=>fs.readdirSync(d,{withFileTypes:true}).flatMap(e=>e.isDirectory()?walk(path.join(d,e.name)):[path.join(d,e.name)]);
const files=walk("dist").map(f=>({f,size:fs.statSync(f).size}));
const sum=r=>files.filter(x=>r.test(x.f)).reduce((a,x)=>a+x.size,0);
const kb=n=>(n/1024).toFixed(1)+" KB";
const zlib=require("zlib");
const gz=r=>files.filter(x=>r.test(x.f)).reduce((a,x)=>a+zlib.gzipSync(fs.readFileSync(x.f)).length,0);
const out=["JS   raw: "+kb(sum(/\.js$/))+"  gzip: "+kb(gz(/\.js$/)),
"CSS  raw: "+kb(sum(/\.css$/))+"  gzip: "+kb(gz(/\.css$/)),
"Images/fonts raw: "+kb(sum(/\.(png|jpe?g|avif|webp|svg|woff2?|ttf)$/i)),
"Total dist: "+kb(files.reduce((a,x)=>a+x.size,0)),
"JS files: "+files.filter(x=>/\.js$/.test(x.f)).length,
"","Largest files:",...files.sort((a,b)=>b.size-a.size).slice(0,8).map(x=>"  "+kb(x.size).padStart(10)+"  "+x.f)];
console.log(out.join("\n"));
fs.writeFileSync(process.argv[1],out.join("\n"));
' "$OUT/$LABEL-bundle.txt"

echo "== 3/3 Lighthouse on /login (3 runs, mobile defaults) =="
npx vite preview --port 4173 >/dev/null 2>&1 &
PREVIEW_PID=$!
trap 'kill $PREVIEW_PID 2>/dev/null || true' EXIT
sleep 4
for i in 1 2 3; do
  npx --yes lighthouse http://localhost:4173/login \
    --only-categories=performance --output=json --output-path="$OUT/$LABEL-lh-login-$i.json" \
    --chrome-flags="--headless=new" --quiet
done
node -e '
const fs=require("fs");const dir=process.argv[1],label=process.argv[2];
const runs=[1,2,3].map(i=>JSON.parse(fs.readFileSync(`${dir}/${label}-lh-login-${i}.json`)));
const pick=(r,id)=>r.audits[id].numericValue;
const med=a=>a.sort((x,y)=>x-y)[1];
const rows=[["Performance score",runs.map(r=>r.categories.performance.score*100)],
["FCP ms",runs.map(r=>pick(r,"first-contentful-paint"))],
["LCP ms",runs.map(r=>pick(r,"largest-contentful-paint"))],
["TBT ms",runs.map(r=>pick(r,"total-blocking-time"))],
["CLS",runs.map(r=>pick(r,"cumulative-layout-shift"))],
["Transfer KB",runs.map(r=>pick(r,"total-byte-weight")/1024)]];
const txt=rows.map(([n,v])=>n.padEnd(18)+"median "+med(v).toFixed(2)).join("\n");
console.log(txt);fs.writeFileSync(`${dir}/${label}-lighthouse-summary.txt`,txt);
' "$OUT" "$LABEL"
echo "Saved to $OUT"
