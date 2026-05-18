/**
 * k6 Load Test — Pricing Service
 *
 * Drei Szenarien:
 *   1. smoke      — Grundfunktion prüfen (1 VU, 30s)
 *   2. load       — Normallast (50 VUs, 2 Min Ramp-up + 3 Min sustained)
 *   3. spike      — Burst-Test (0 → 200 VUs in 10s, zeigt Cache-Resilienz)
 *
 * Starten:
 *   Smoke:  k6 run --env SCENARIO=smoke  k6/load-test.js
 *   Load:   k6 run --env SCENARIO=load   k6/load-test.js
 *   Spike:  k6 run --env SCENARIO=spike  k6/load-test.js
 *   Alle:   k6 run k6/load-test.js
 */

import http from 'k6/http';
import { check, sleep } from 'k6';
import { Rate, Trend } from 'k6/metrics';

// ── Custom Metrics ──────────────────────────────────────────────────────────
const errorRate   = new Rate('error_rate');
const cacheHitDuration = new Trend('cache_hit_duration', true);

// ── Instruments die im Cache sein sollten (PriceFeedPoller produziert sie) ──
const INSTRUMENTS = [
    { symbol: 'BTC',  currency: 'USD' },
    { symbol: 'GME',  currency: 'USD' },
    { symbol: 'GOLD', currency: 'USD' },
    { symbol: 'EUR',  currency: 'USD' },
];

// ── Szenarien ────────────────────────────────────────────────────────────────
export const options = {
    scenarios: {

        // 1. Smoke — läuft immer zuerst, prüft ob Service grundsätzlich antwortet
        smoke: {
            executor: 'constant-vus',
            vus: 1,
            duration: '30s',
            tags: { scenario: 'smoke' },
        },

        // 2. Load — realistische Dauerlast, Cache sollte warm bleiben
        load: {
            executor: 'ramping-vus',
            startVUs: 0,
            stages: [
                { duration: '1m', target: 50 },   // Ramp-up
                { duration: '3m', target: 50 },   // Sustained load
                { duration: '30s', target: 0  },  // Ramp-down
            ],
            startTime: '35s',                   // Nach Smoke starten
            tags: { scenario: 'load' },
        },

        // 3. Spike — Burst auf 200 VUs, zeigt ob Cache unter Last stabil bleibt
        spike: {
            executor: 'ramping-vus',
            startVUs: 0,
            stages: [
                { duration: '10s', target: 200 }, // Harter Spike
                { duration: '30s', target: 200 }, // Spike halten
                { duration: '10s', target: 0   }, // Abfall
            ],
            startTime: '6m',                    // Nach Load starten
            tags: { scenario: 'spike' },
        },
    },

    // ── Akzeptanzkriterien ─────────────────────────────────────────────────────
    thresholds: {
        // 95% der Requests unter 200ms (Cache-Hit erwartet)
        http_req_duration: ['p(95)<200'],
        // Fehlerrate unter 1%
        error_rate: ['rate<0.01'],
        // HTTP Status 200 oder 503 (503 = kein Cache-Eintrag für UNKNOWN)
        http_req_failed: ['rate<0.01'],
    },
};

// ── Test Logic ───────────────────────────────────────────────────────────────
export default function () {
    // Zufälliges Instrument wählen
    const instrument = INSTRUMENTS[Math.floor(Math.random() * INSTRUMENTS.length)];

    const url = `http://localhost:8080/api/v1/prices?symbol=${instrument.symbol}&currency=${instrument.currency}`;

    const start = Date.now();
    const res = http.get(url, {
        tags: { instrument: `${instrument.symbol}_${instrument.currency}` },
    });
    const duration = Date.now() - start;

    // ── Assertions ─────────────────────────────────────────────────────────────
    const success = check(res, {
        'status is 200':           (r) => r.status === 200,
        'has symbol in body':      (r) => r.json('symbol') === instrument.symbol,
        'has value in body':       (r) => r.json('value') !== null,
        'response time < 500ms':   (r) => r.timings.duration < 500,
    });

    // Metriken tracken
    errorRate.add(!success);
    if (res.status === 200) {
        cacheHitDuration.add(duration);
    }

    sleep(0.1); // 100ms Pause zwischen Requests pro VU
}

// ── Teardown — Summary ausgeben ──────────────────────────────────────────────
export function handleSummary(data) {
    const summary = {
        'total_requests':    data.metrics.http_reqs?.values?.count ?? 0,
        'error_rate_pct':    ((data.metrics.error_rate?.values?.rate ?? 0) * 100).toFixed(2) + '%',
        'p95_duration_ms':   data.metrics.http_req_duration?.values?.['p(95)']?.toFixed(2) ?? 'n/a',
        'p99_duration_ms':   data.metrics.http_req_duration?.values?.['p(99)']?.toFixed(2) ?? 'n/a',
        'avg_duration_ms':   data.metrics.http_req_duration?.values?.avg?.toFixed(2) ?? 'n/a',
        'cache_hit_p95_ms':  data.metrics.cache_hit_duration?.values?.['p(95)']?.toFixed(2) ?? 'n/a',
    };

    console.log('\n╔══════════════════════════════════════╗');
    console.log(  '║       Pricing Service — k6 Summary   ║');
    console.log(  '╠══════════════════════════════════════╣');
    for (const [key, val] of Object.entries(summary)) {
        console.log(`║  ${key.padEnd(22)} ${String(val).padStart(10)}  ║`);
    }
    console.log(  '╚══════════════════════════════════════╝\n');

    return {
        'k6/summary.json': JSON.stringify(data),
    };
}
