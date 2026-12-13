#!/usr/bin/env bash
# Smoke-test every Scouter Worker route.
#   scripts/smoke.sh https://api.scouter.trade
#   scripts/smoke.sh http://127.0.0.1:8787
# Needs curl + jq. Pauses between upstream-backed calls: the Jupiter key allows ~10 req per window
# and GeckoTerminal's public tier (no CoinGecko key) 429s after a handful of quick calls.
# WARN lines flag degraded-but-valid answers (no candles, fairPrice null, stale data).
set -uo pipefail

BASE="${1:?usage: smoke.sh <baseUrl>}"
BASE="${BASE%/}"
SOL=So11111111111111111111111111111111111111112
USDC=EPjFWdd5AufqSSqeM2qN1xzybapC8G4wEGGkZwyTDt1v
TSLAX=XsDoVfqeBukxuZHWhdvWHBhgEHjGNst4MLodqsJHzoB
BONK=DezXAZ8z7PnrnRJjz3wXBoRgixCa6xjnB7YaB1pPB263
LITTERBOX=6tZT9AUcQn4iHMH79YZEXSy55kDLQ4VbA3PMtfLVNsFX
PAUSE="${SMOKE_PAUSE:-4}"

pass=0
fail=0
warn=0
BODY=""
STATUS=""

req() { # req METHOD PATH [DATA]
  local out
  if [[ $# -ge 3 ]]; then
    out=$(curl -sS -m 25 -X "$1" -H 'content-type: application/json' --data "$3" -w $'\n%{http_code}' "$BASE$2")
  else
    out=$(curl -sS -m 25 -X "$1" -w $'\n%{http_code}' "$BASE$2")
  fi
  STATUS="${out##*$'\n'}"
  BODY="${out%$'\n'*}"
}

check() { # check NAME EXPECTED_STATUS JQ_FILTER(must output true)
  local name="$1" want="$2" filter="$3" ok
  ok=$(printf '%s' "$BODY" | jq -r "$filter" 2>/dev/null || echo "jq-error")
  if [[ "$STATUS" == "$want" && "$ok" == "true" ]]; then
    pass=$((pass + 1))
    printf 'PASS  %-44s %s\n' "$name" "$(printf '%s' "$BODY" | jq -c "${4:-empty}" 2>/dev/null | head -c 160)"
  else
    fail=$((fail + 1))
    printf 'FAIL  %-44s status=%s filter=%s body=%s\n' "$name" "$STATUS" "$ok" "$(printf '%s' "$BODY" | head -c 300)"
  fi
}

warn_if() { # warn_if NAME JQ_FILTER(true = degraded)
  local w
  w=$(printf '%s' "$BODY" | jq -r "$2" 2>/dev/null || echo false)
  if [[ "$w" == "true" ]]; then
    warn=$((warn + 1))
    printf 'WARN  %-44s %s\n' "$1" "degraded: $2"
  fi
}

echo "Smoke test: $BASE"

req GET /v1/health
check "health" 200 '.ok == true and (.mode == "public" or .mode == "analyst") and .attribution == "Data by CoinGecko API"' '{mode,version}'

req GET "/v1/resolve?q=%24TSLAx"
check 'resolve $TSLAx' 200 ".best.mint == \"$TSLAX\" and .best.scouterCheck == \"VERIFIED\" and .clonesFiltered >= 1" '{best: .best.symbol, clonesFiltered, n: (.candidates|length), partial}'
sleep "$PAUSE"

req GET "/v1/resolve?q=BONK"
check "resolve BONK" 200 ".best.mint == \"$BONK\"" '{best: .best.symbol, clonesFiltered, partial}'
sleep "$PAUSE"

req GET "/v1/resolve?q=$USDC"
check "resolve <USDC mint>" 200 ".best.mint == \"$USDC\" and .query.kind == \"mint\"" '{best: .best.symbol, kind: .query.kind}'
sleep "$PAUSE"

req GET "/v1/resolve/batch?q=%24TSLAx,BONK,$USDC,bad!,%24TSLAx"
check "resolve/batch \$TSLAx,BONK,<USDC>,junk,dup" 200 ".results|length == 5 and .[0].result.best.mint == \"$TSLAX\" and .[1].result.best.mint == \"$BONK\" and .[2].result.best.mint == \"$USDC\" and .[3].error.code == \"BAD_REQUEST\" and .[4].result.best.mint == \"$TSLAX\"" '[.results[]|if .result then .result.best.symbol else .error.code end]'
warn_if "resolve/batch" '[.results[].result.partial]|any'
sleep "$PAUSE"

req GET "/v1/token/$TSLAX?tf=1h"
check "token TSLAx 1h" 200 '.symbol == "TSLAx" and (.priceUsd|type) == "number" and .scouterCheck.label == "Scouter check" and .attribution == "Data by CoinGecko API" and (.txns24h|type) == "object"' '{priceUsd, liq: .liquidityUsd, gtScore, candles: (.candles|length), verdict: .scouterCheck.verdict, topHolders: (.topHolders|type), topTraders: (.topTraders|type), txns24h, stale}'
warn_if "token TSLAx 1h" '(.candles|length) == 0 or .stale == true or .gtScore == null'
sleep "$PAUSE"

# Weekly/monthly are aggregated by the Worker from daily candles: Monday / 1st-of-month buckets.
# TSLAx's top pool dates from 2026-02, so 1w is offered in both modes and 1mo only in analyst mode.
req GET "/v1/token/$TSLAX?tf=1w"
check "token TSLAx 1w" 200 '.timeframe == "1w" and any(.timeframes[]; . == "1w") and (.candles|length) <= 60 and (.candles|map((.[0] / 86400 + 3) % 7 == 0)|all)' '{timeframes, candles: (.candles|length), first: (.candles[0][0]|if . then todate else null end), stale}'
warn_if "token TSLAx 1w" '(.candles|length) == 0 or .stale == true'
sleep "$PAUSE"

req GET "/v1/token/$TSLAX?tf=1mo"
check "token TSLAx 1mo" 200 '.timeframe == "1mo" and (any(.timeframes[]; . == "1mo") == (.mode == "analyst")) and (.candles|length) <= 60 and (.candles|map(.[0]|todate|endswith("-01T00:00:00Z"))|all)' '{mode, candles: (.candles|length), first: (.candles[0][0]|if . then todate else null end), stale}'
warn_if "token TSLAx 1mo" '(.candles|length) == 0 or .stale == true'
sleep "$PAUSE"

req GET "/v1/token/$SOL?tf=15m"
check "token SOL 15m" 200 '.decimals == 9 and (.priceUsd|type) == "number"' '{symbol, priceUsd, pool: .topPool.name, candles: (.candles|length), verdict: .scouterCheck.verdict, stale}'
warn_if "token SOL 15m" '(.candles|length) == 0 or .stale == true'
sleep "$PAUSE"

req GET "/v1/prices?mints=$SOL,$USDC,$TSLAX"
check "prices SOL,USDC,TSLAx" 200 "(.prices[\"$SOL\"].usd|type) == \"number\" and (.prices[\"$USDC\"].usd|type) == \"number\"" '.prices|map_values(.usd)'
warn_if "prices" '.stale == true'
sleep "$PAUSE"

req GET "/v1/identity/$LITTERBOX"
check "identity <plain wallet>" 200 '(.hasSgt == false or .hasSgt == true) and (.skrDomain == null or (.skrDomain|type) == "string") and .partial == false' '{hasSgt, skrDomain, partial, stale}'
warn_if "identity" '.stale == true'
sleep "$PAUSE"

req GET "/v1/wallet/$LITTERBOX?mints=$SOL"
check "wallet <litterbox>" 200 '(.available == true or .available == false) and .attribution == "Data by CoinGecko API"' '{available, totalHoldings, pnlAvailable, stale}'
warn_if "wallet" '.stale == true'
sleep "$PAUSE"

req GET "/v1/resolve?q=3a59bom116KYcvHZgRgNWfa67PhbeH1gr82YvUfX8gEZ"
check "resolve fake SKR mint -> COPYCAT" 200 '.best.scouterCheck == "COPYCAT"' '{symbol: .best.symbol, scouterCheck: .best.scouterCheck, partial}'
sleep "$PAUSE"

req GET "/v1/swap/order?inputMint=$SOL&outputMint=$USDC&amount=12000000"
check "swap/order 0.012 SOL->USDC (quote only)" 200 '.inAmount == "12000000" and (.outAmount|tonumber) > 0 and .transaction == null and (.requestId|type) == "string" and (.fairPrice == null or .fairPrice.label == "Scouter fair-price check")' '{outAmount, router, fairPrice: (.fairPrice|if . then {spreadBps, warning} else null end)}'
warn_if "swap/order" '.fairPrice == null'
sleep "$PAUSE"

req POST /v1/swap/execute '{"signedTransaction":"bad!","requestId":"x"}'
check "swap/execute rejects bad body" 400 '.error.code == "BAD_REQUEST"' '.error.code'

req GET "/v1/resolve?q=..%2F..%2Fetc"
check "resolve rejects junk" 400 '.error.code == "BAD_REQUEST"' '.error.code'

req GET "/v1/resolve/batch?q=A,B,C,D,E,F,G,H,I"
check "resolve/batch rejects 9 items" 400 '.error.code == "BAD_REQUEST"' '.error.code'

req GET "/v1/swap/order?inputMint=$SOL&outputMint=$USDC&amount=1&slippageBps=9999"
check "swap/order rejects unknown param" 400 '.error.code == "BAD_REQUEST"' '.error.code'

req GET "/v1/token/notamint"
check "token rejects bad mint" 400 '.error.code == "BAD_REQUEST"' '.error.code'

req GET "/v1/identity/notanaddress"
check "identity rejects bad address" 400 '.error.code == "BAD_REQUEST"' '.error.code'

req GET "/v1/token/$TSLAX?tf=1M"
check "token rejects tf=1M (month is 1mo)" 400 '.error.code == "BAD_REQUEST"' '.error.code'

req GET "/v1/nope"
check "unknown route" 404 '.error.code == "NOT_FOUND"' '.error.code'

echo "----"
echo "passed: $pass  failed: $fail  warnings: $warn"
[[ $fail -eq 0 ]]
