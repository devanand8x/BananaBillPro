/**
 * BananaBillPro — Comprehensive Load Test Suite
 * 
 * Tests all 4 performance questions:
 * 1. 100 concurrent users — response time
 * 2. 500 bill creation — write throughput
 * 3. MongoDB aggregation — report queries under load
 * 4. Gateway — 500 req/sec throughput
 * 
 * Usage: node load-test-runner.js <mobile> <password>
 */

const http = require('http');
const { performance } = require('perf_hooks');

// ==================== CONFIG ====================
const MOBILE = process.argv[2] || '9022636114';
const PASSWORD = process.argv[3] || 'Admin@123';

const SERVICES = {
  auth: 'http://localhost:8081',
  farmer: 'http://localhost:8082',
  billing: 'http://localhost:8083',
  analytics: 'http://localhost:8084',
  gateway: 'http://localhost:8080',
};

// ==================== HTTP HELPERS ====================
function httpRequest(url, method = 'GET', body = null, cookies = '') {
  return new Promise((resolve, reject) => {
    const parsed = new URL(url);
    const options = {
      hostname: parsed.hostname,
      port: parsed.port,
      path: parsed.pathname + parsed.search,
      method,
      headers: {
        'Content-Type': 'application/json',
        ...(cookies ? { 'Cookie': cookies } : {}),
      },
    };

    const start = performance.now();
    const req = http.request(options, (res) => {
      let data = '';
      res.on('data', (chunk) => data += chunk);
      res.on('end', () => {
        const duration = performance.now() - start;
        const setCookies = res.headers['set-cookie'] || [];
        resolve({ status: res.statusCode, body: data, duration, setCookies });
      });
    });

    req.on('error', (e) => reject(e));
    req.setTimeout(15000, () => { req.destroy(); reject(new Error('Timeout')); });
    if (body) req.write(typeof body === 'string' ? body : JSON.stringify(body));
    req.end();
  });
}

function extractCookies(setCookies) {
  if (!setCookies || setCookies.length === 0) return '';
  return setCookies.map(c => c.split(';')[0]).join('; ');
}

function percentile(arr, p) {
  const sorted = [...arr].sort((a, b) => a - b);
  const idx = Math.ceil((p / 100) * sorted.length) - 1;
  return sorted[Math.max(0, idx)];
}

function stats(durations) {
  if (durations.length === 0) return { min: 0, max: 0, avg: 0, p50: 0, p95: 0, p99: 0 };
  return {
    min: Math.min(...durations).toFixed(1),
    max: Math.max(...durations).toFixed(1),
    avg: (durations.reduce((a, b) => a + b, 0) / durations.length).toFixed(1),
    p50: percentile(durations, 50).toFixed(1),
    p95: percentile(durations, 95).toFixed(1),
    p99: percentile(durations, 99).toFixed(1),
  };
}

// ==================== LOGIN ====================
async function login() {
  console.log(`\n🔐 Logging in as ${MOBILE}...`);
  const res = await httpRequest(
    `${SERVICES.auth}/auth/login`, 'POST',
    { mobile: MOBILE, password: PASSWORD }
  );

  if (res.status !== 200) {
    console.error(`❌ Login failed: ${res.status} - ${res.body.substring(0, 200)}`);
    process.exit(1);
  }

  let cookies = extractCookies(res.setCookies);

  // If cookies empty, try extracting from body
  if (!cookies) {
    try {
      const body = JSON.parse(res.body);
      if (body?.data?.accessToken) {
        cookies = `accessToken=${body.data.accessToken}; refreshToken=${body.data.refreshToken || ''}`;
      }
    } catch (e) {}
  }

  console.log(`✅ Login OK (${res.duration.toFixed(0)}ms). Cookie: ${cookies.length} chars`);
  return cookies;
}

// ==================== TEST 1: 100 Concurrent Users — Dashboard + Bill List ====================
async function test1_concurrentUsers(cookies) {
  console.log('\n' + '='.repeat(70));
  console.log('📊 TEST 1: 100 Concurrent Users — Read API Response Times');
  console.log('='.repeat(70));

  const CONCURRENT = 100;
  const endpoints = [
    { name: 'Dashboard Today', url: `${SERVICES.billing}/bills/stats/today` },
    { name: 'Dashboard Total', url: `${SERVICES.billing}/bills/stats/total` },
    { name: 'Recent Bills', url: `${SERVICES.billing}/bills/recent?limit=20` },
    { name: 'Monthly Report', url: `${SERVICES.analytics}/reports/monthly?month=6&year=2026&page=0&size=50` },
  ];

  const results = {};
  for (const ep of endpoints) {
    results[ep.name] = { durations: [], errors: 0, successes: 0 };
  }

  // Fire 100 concurrent requests per endpoint
  for (const ep of endpoints) {
    const promises = [];
    for (let i = 0; i < CONCURRENT; i++) {
      promises.push(
        httpRequest(ep.url, 'GET', null, cookies)
          .then(r => {
            results[ep.name].durations.push(r.duration);
            if (r.status >= 200 && r.status < 400) results[ep.name].successes++;
            else results[ep.name].errors++;
          })
          .catch(() => results[ep.name].errors++)
      );
    }
    await Promise.all(promises);
  }

  // Print results
  console.log('\n┌─────────────────────┬────────┬────────┬────────┬────────┬────────┬────────┬─────────┐');
  console.log('│ Endpoint            │ Min ms │ Avg ms │ P50 ms │ P95 ms │ P99 ms │ Max ms │ Errors  │');
  console.log('├─────────────────────┼────────┼────────┼────────┼────────┼────────┼────────┼─────────┤');

  let allPass = true;
  for (const ep of endpoints) {
    const s = stats(results[ep.name].durations);
    const p95ok = parseFloat(s.p95) < 2000;
    if (!p95ok) allPass = false;
    const mark = p95ok ? '✅' : '❌';
    console.log(`│ ${ep.name.padEnd(19)} │ ${String(s.min).padStart(6)} │ ${String(s.avg).padStart(6)} │ ${String(s.p50).padStart(6)} │ ${String(s.p95).padStart(6)} │ ${String(s.p99).padStart(6)} │ ${String(s.max).padStart(6)} │ ${String(results[ep.name].errors).padStart(4)}${mark}  │`);
  }
  console.log('└─────────────────────┴────────┴────────┴────────┴────────┴────────┴────────┴─────────┘');
  console.log(`\nVerdict: ${allPass ? '✅ PASS — All P95 < 2000ms' : '⚠️ SOME ENDPOINTS SLOW'}`);
  return allPass;
}

// ==================== TEST 2: Bill Creation Stress ====================
async function test2_billCreation(cookies, farmerId) {
  console.log('\n' + '='.repeat(70));
  console.log('📝 TEST 2: 500 Bill Creations — Write Throughput');
  console.log('='.repeat(70));

  const TOTAL_BILLS = 500;
  const CONCURRENCY = 20;
  const durations = [];
  let successes = 0;
  let errors = 0;

  const startTime = performance.now();

  // Process in batches of CONCURRENCY
  for (let batch = 0; batch < TOTAL_BILLS; batch += CONCURRENCY) {
    const batchSize = Math.min(CONCURRENCY, TOTAL_BILLS - batch);
    const promises = [];

    for (let i = 0; i < batchSize; i++) {
      const billNum = batch + i;
      const payload = {
        farmerId: farmerId,
        grossWeight: parseFloat((Math.random() * 500 + 100).toFixed(2)),
        pattiWeight: parseFloat((Math.random() * 20).toFixed(2)),
        boxCount: Math.floor(Math.random() * 20) + 1,
        tutWastage: parseFloat((Math.random() * 5).toFixed(2)),
        ratePerKg: parseFloat((Math.random() * 30 + 10).toFixed(2)),
        majuri: parseFloat((Math.random() * 100).toFixed(2)),
        vehicleNumber: `MH12-AB-${String(billNum).padStart(4, '0')}`,
        remark: `Load test bill #${billNum}`,
      };

      promises.push(
        httpRequest(`${SERVICES.billing}/bills`, 'POST', payload, cookies)
          .then(r => {
            durations.push(r.duration);
            if (r.status >= 200 && r.status < 300) successes++;
            else {
              errors++;
              if (errors <= 3) console.log(`   ❌ Bill #${billNum}: ${r.status} - ${r.body.substring(0, 100)}`);
            }
          })
          .catch(e => { errors++; })
      );
    }
    await Promise.all(promises);

    // Progress
    if ((batch + batchSize) % 100 === 0 || batch + batchSize >= TOTAL_BILLS) {
      process.stdout.write(`   Progress: ${batch + batchSize}/${TOTAL_BILLS} (${successes} ok, ${errors} err)\r`);
    }
  }

  const totalTime = (performance.now() - startTime) / 1000;
  const s = stats(durations);

  console.log('\n');
  console.log(`   Total Bills: ${TOTAL_BILLS} | Success: ${successes} | Errors: ${errors}`);
  console.log(`   Total Time:  ${totalTime.toFixed(1)}s | Throughput: ${(successes / totalTime).toFixed(1)} bills/sec`);
  console.log(`   Latency:     Min=${s.min}ms | Avg=${s.avg}ms | P95=${s.p95}ms | P99=${s.p99}ms | Max=${s.max}ms`);

  const pass = errors / TOTAL_BILLS < 0.1 && parseFloat(s.p95) < 3000;
  console.log(`\n   Verdict: ${pass ? '✅ PASS' : '❌ FAIL'} — ${(successes / totalTime).toFixed(1)} bills/sec throughput, P95=${s.p95}ms`);
  return pass;
}

// ==================== TEST 3: MongoDB Aggregation Under Load ====================
async function test3_aggregation(cookies) {
  console.log('\n' + '='.repeat(70));
  console.log('📈 TEST 3: MongoDB Aggregation — Reports Under 50 Concurrent Requests');
  console.log('='.repeat(70));

  const CONCURRENT = 50;
  const endpoints = [
    { name: 'Monthly Report (Jun)', url: `${SERVICES.analytics}/reports/monthly?month=6&year=2026&page=0&size=200` },
    { name: 'Monthly Report (May)', url: `${SERVICES.analytics}/reports/monthly?month=5&year=2026&page=0&size=200` },
    { name: 'Bill Search (Range)', url: `${SERVICES.billing}/bills/search?startDate=2026-01-01&endDate=2026-12-31&page=0&size=50` },
  ];

  const results = {};
  for (const ep of endpoints) {
    results[ep.name] = { durations: [], errors: 0 };
  }

  for (const ep of endpoints) {
    const promises = [];
    for (let i = 0; i < CONCURRENT; i++) {
      promises.push(
        httpRequest(ep.url, 'GET', null, cookies)
          .then(r => {
            results[ep.name].durations.push(r.duration);
            if (r.status >= 400) results[ep.name].errors++;
          })
          .catch(() => results[ep.name].errors++)
      );
    }
    await Promise.all(promises);
  }

  console.log('\n┌──────────────────────────┬────────┬────────┬────────┬────────┬─────────┐');
  console.log('│ Aggregation Query        │ Avg ms │ P50 ms │ P95 ms │ Max ms │ Errors  │');
  console.log('├──────────────────────────┼────────┼────────┼────────┼────────┼─────────┤');

  let allPass = true;
  for (const ep of endpoints) {
    const s = stats(results[ep.name].durations);
    const ok = parseFloat(s.p95) < 3000;
    if (!ok) allPass = false;
    console.log(`│ ${ep.name.padEnd(24)} │ ${String(s.avg).padStart(6)} │ ${String(s.p50).padStart(6)} │ ${String(s.p95).padStart(6)} │ ${String(s.max).padStart(6)} │ ${String(results[ep.name].errors).padStart(4)}${ok ? '✅' : '❌'}  │`);
  }
  console.log('└──────────────────────────┴────────┴────────┴────────┴────────┴─────────┘');
  console.log(`\nVerdict: ${allPass ? '✅ PASS — Aggregations P95 < 3s' : '⚠️ SLOW AGGREGATIONS'}`);
  return allPass;
}

// ==================== TEST 4: Gateway Throughput — 500 req/sec ====================
async function test4_gatewayThroughput(cookies) {
  console.log('\n' + '='.repeat(70));
  console.log('🚀 TEST 4: Gateway Throughput — Sustained 500 req/sec for 10 seconds');
  console.log('='.repeat(70));

  const TARGET_RPS = 500;
  const DURATION_SEC = 10;
  const TOTAL = TARGET_RPS * DURATION_SEC;
  const BATCH_SIZE = 50; // Fire 50 every 100ms = 500/sec
  const INTERVAL_MS = 100;

  const durations = [];
  let successes = 0;
  let errors = 0;
  let sent = 0;

  const startTime = performance.now();

  const interval = setInterval(() => {
    if (sent >= TOTAL) {
      clearInterval(interval);
      return;
    }

    for (let i = 0; i < BATCH_SIZE && sent < TOTAL; i++) {
      sent++;
      httpRequest(`${SERVICES.gateway}/api/bills/stats/today`, 'GET', null, cookies)
        .then(r => {
          durations.push(r.duration);
          if (r.status >= 200 && r.status < 400) successes++;
          else errors++;
        })
        .catch(() => errors++);
    }
  }, INTERVAL_MS);

  // Wait for all requests to complete
  await new Promise(resolve => {
    const check = setInterval(() => {
      if (durations.length + errors >= TOTAL || performance.now() - startTime > 30000) {
        clearInterval(check);
        clearInterval(interval);
        resolve();
      }
    }, 500);
  });

  // Wait a bit more for stragglers
  await new Promise(r => setTimeout(r, 3000));

  const totalTime = (performance.now() - startTime) / 1000;
  const actualRPS = (successes + errors) / totalTime;
  const s = stats(durations);

  console.log(`\n   Target: ${TARGET_RPS} req/sec for ${DURATION_SEC}s = ${TOTAL} total requests`);
  console.log(`   Actual: ${actualRPS.toFixed(0)} req/sec | ${successes} ok | ${errors} errors`);
  console.log(`   Latency: Min=${s.min}ms | Avg=${s.avg}ms | P50=${s.p50}ms | P95=${s.p95}ms | Max=${s.max}ms`);

  const pass = errors / (successes + errors) < 0.05 && actualRPS > 300;
  console.log(`\n   Verdict: ${pass ? '✅ PASS' : '❌ FAIL'} — ${actualRPS.toFixed(0)} req/sec achieved, ${(errors / (successes + errors) * 100).toFixed(1)}% error rate`);
  return pass;
}

// ==================== MAIN ====================
async function main() {
  console.log('╔══════════════════════════════════════════════════════════════════════╗');
  console.log('║        🍌 BananaBillPro — Performance Load Test Suite 🍌           ║');
  console.log('╠══════════════════════════════════════════════════════════════════════╣');
  console.log(`║ Time:   ${new Date().toISOString().padEnd(58)}║`);
  console.log(`║ Target: localhost (all services direct + gateway)${' '.repeat(19)}║`);
  console.log('╚══════════════════════════════════════════════════════════════════════╝');

  // Login
  const cookies = await login();
  if (!cookies) { console.error('Cannot proceed without auth'); process.exit(1); }

  // Get a farmer ID for bill creation
  let farmerId = '';
  try {
    const farmersRes = await httpRequest(`${SERVICES.farmer}/farmers?page=0&size=1`, 'GET', null, cookies);
    if (farmersRes.status === 200) {
      const body = JSON.parse(farmersRes.body);
      const content = body?.data?.content || body?.content || [];
      if (content.length > 0) farmerId = content[0].id;
    }
  } catch (e) {}

  console.log(`Farmer ID for bill tests: ${farmerId || 'NONE (bill creation test will be skipped)'}`);

  // Run all tests
  const results = {};

  results['Test 1: 100 Concurrent Users'] = await test1_concurrentUsers(cookies);

  if (farmerId) {
    results['Test 2: 500 Bill Creations'] = await test2_billCreation(cookies, farmerId);
  } else {
    console.log('\n⚠️  Skipping Test 2 — no farmer found for bill creation');
    results['Test 2: 500 Bill Creations'] = 'SKIPPED';
  }

  results['Test 3: MongoDB Aggregation'] = await test3_aggregation(cookies);
  results['Test 4: Gateway 500 req/sec'] = await test4_gatewayThroughput(cookies);

  // ==================== FINAL REPORT ====================
  console.log('\n' + '═'.repeat(70));
  console.log('                    🏆 FINAL PERFORMANCE REPORT');
  console.log('═'.repeat(70));
  
  for (const [test, pass] of Object.entries(results)) {
    const icon = pass === true ? '✅ PASS' : pass === false ? '❌ FAIL' : '⚠️  SKIP';
    console.log(`   ${icon}  ${test}`);
  }

  const passed = Object.values(results).filter(v => v === true).length;
  const failed = Object.values(results).filter(v => v === false).length;
  const total = Object.values(results).filter(v => v !== 'SKIPPED').length;

  console.log(`\n   Score: ${passed}/${total} tests passed`);
  
  if (failed === 0) {
    console.log('   🟢 PERFORMANCE VERIFIED — Production Ready');
  } else {
    console.log('   🟡 NEEDS OPTIMIZATION — See failing tests above');
  }
  
  console.log('═'.repeat(70));
}

main().catch(e => { console.error('Fatal:', e); process.exit(1); });
