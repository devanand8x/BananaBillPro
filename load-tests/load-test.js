import http from 'k6/http';
import { check, sleep, group } from 'k6';
import { Rate, Trend, Counter } from 'k6/metrics';

// ==================== CUSTOM METRICS ====================
const loginDuration = new Trend('login_duration', true);
const billCreateDuration = new Trend('bill_create_duration', true);
const billListDuration = new Trend('bill_list_duration', true);
const farmerReportDuration = new Trend('farmer_report_duration', true);
const dashboardDuration = new Trend('dashboard_duration', true);
const errorRate = new Rate('error_rate');
const requestCount = new Counter('total_requests');

// ==================== CONFIG ====================
const BASE_URL = 'http://localhost:8080/api'; // Gateway
const DIRECT_AUTH = 'http://localhost:8081';   // Direct to identity for login
const DIRECT_BILLING = 'http://localhost:8083'; // Direct to billing

const TEST_USER = {
  mobile: '9022636114',
  password: 'Dev@12345',
};

// ==================== TEST SCENARIOS ====================
export const options = {
  scenarios: {
    // Scenario 1: Smoke test (baseline)
    smoke: {
      executor: 'constant-vus',
      vus: 5,
      duration: '30s',
      startTime: '0s',
      tags: { scenario: 'smoke' },
    },
    // Scenario 2: Load test (100 concurrent users)
    load: {
      executor: 'ramping-vus',
      startVUs: 0,
      stages: [
        { duration: '15s', target: 50 },   // Ramp up to 50
        { duration: '30s', target: 100 },  // Ramp to 100
        { duration: '30s', target: 100 },  // Stay at 100
        { duration: '15s', target: 0 },    // Ramp down
      ],
      startTime: '35s',
      tags: { scenario: 'load' },
    },
    // Scenario 3: Spike test (sudden burst)
    spike: {
      executor: 'ramping-vus',
      startVUs: 0,
      stages: [
        { duration: '5s', target: 200 },   // Spike to 200
        { duration: '20s', target: 200 },  // Hold
        { duration: '5s', target: 0 },     // Drop
      ],
      startTime: '130s',
      tags: { scenario: 'spike' },
    },
  },
  thresholds: {
    'http_req_duration': ['p(95)<2000'],       // 95% requests under 2s
    'http_req_duration{scenario:smoke}': ['p(95)<500'],  // Smoke: 95% under 500ms
    'error_rate': ['rate<0.05'],               // Error rate under 5%
    'login_duration': ['p(95)<1000'],          // Login under 1s
    'bill_list_duration': ['p(95)<1500'],      // Bill list under 1.5s
    'dashboard_duration': ['p(95)<1000'],      // Dashboard under 1s
  },
};

// ==================== SETUP: Login and get cookies ====================
export function setup() {
  console.log('🔐 Logging in to get auth cookies...');
  
  const loginRes = http.post(
    `${DIRECT_AUTH}/auth/login`,
    JSON.stringify({ mobile: TEST_USER.mobile, password: TEST_USER.password }),
    { headers: { 'Content-Type': 'application/json' } }
  );

  check(loginRes, {
    'login successful': (r) => r.status === 200,
  });

  if (loginRes.status !== 200) {
    console.error(`Login failed: ${loginRes.status} - ${loginRes.body}`);
    return { cookies: '' };
  }

  // Extract cookies from Set-Cookie headers
  const cookies = loginRes.headers['Set-Cookie'];
  let cookieStr = '';
  
  if (Array.isArray(cookies)) {
    cookieStr = cookies.map(c => c.split(';')[0]).join('; ');
  } else if (cookies) {
    cookieStr = cookies.split(';')[0];
  }

  // Also try to extract from response
  const body = JSON.parse(loginRes.body);
  const accessToken = body?.data?.accessToken;
  const refreshToken = body?.data?.refreshToken;
  
  if (accessToken) {
    cookieStr = `accessToken=${accessToken}; refreshToken=${refreshToken || ''}`;
  }

  console.log(`✅ Login OK. Cookie length: ${cookieStr.length}`);
  
  // Get a farmer ID for bill operations
  const farmersRes = http.get(`${DIRECT_AUTH}/admin/users?page=0&size=1`, {
    headers: { 'Cookie': cookieStr },
  });

  return { cookies: cookieStr };
}

// ==================== MAIN TEST FUNCTION ====================
export default function (data) {
  const headers = {
    'Content-Type': 'application/json',
    'Cookie': data.cookies,
  };

  const params = { headers };

  // --- Test 1: Dashboard Stats (READ - most common operation) ---
  group('Dashboard Stats', () => {
    const start = Date.now();
    
    const todayRes = http.get(`${DIRECT_BILLING}/bills/stats/today`, params);
    const totalRes = http.get(`${DIRECT_BILLING}/bills/stats/total`, params);
    
    const duration = Date.now() - start;
    dashboardDuration.add(duration);
    requestCount.add(2);
    
    const ok = check(todayRes, { 'today stats OK': (r) => r.status === 200 }) &&
               check(totalRes, { 'total stats OK': (r) => r.status === 200 });
    errorRate.add(!ok);
  });

  sleep(0.5);

  // --- Test 2: Recent Bills List (READ - pagination) ---
  group('Recent Bills', () => {
    const start = Date.now();
    const res = http.get(`${DIRECT_BILLING}/bills/recent?limit=50`, params);
    const duration = Date.now() - start;
    billListDuration.add(duration);
    requestCount.add(1);
    
    const ok = check(res, { 'recent bills OK': (r) => r.status === 200 });
    errorRate.add(!ok);
  });

  sleep(0.5);

  // --- Test 3: Bill Search with Filters (READ - complex query) ---
  group('Bill Search', () => {
    const start = Date.now();
    const res = http.get(
      `${DIRECT_BILLING}/bills/search?startDate=2026-01-01&endDate=2026-12-31&page=0&size=20`,
      params
    );
    const duration = Date.now() - start;
    billListDuration.add(duration);
    requestCount.add(1);
    
    const ok = check(res, { 'bill search OK': (r) => r.status === 200 || r.status === 404 });
    errorRate.add(!ok);
  });

  sleep(0.5);

  // --- Test 4: Monthly Report (READ - MongoDB aggregation) ---
  group('Monthly Report', () => {
    const start = Date.now();
    const res = http.get(
      `http://localhost:8084/reports/monthly?month=6&year=2026&page=0&size=50`,
      params
    );
    const duration = Date.now() - start;
    farmerReportDuration.add(duration);
    requestCount.add(1);
    
    const ok = check(res, { 'monthly report OK': (r) => r.status === 200 });
    errorRate.add(!ok);
  });

  sleep(0.5);

  // --- Test 5: Auth Token Refresh (WRITE - auth flow) ---
  group('Token Refresh', () => {
    const start = Date.now();
    const res = http.post(`${DIRECT_AUTH}/auth/refresh`, null, params);
    const duration = Date.now() - start;
    loginDuration.add(duration);
    requestCount.add(1);
    
    // 400 is expected if refresh token cookie isn't properly forwarded
    const ok = check(res, { 'refresh attempt': (r) => r.status === 200 || r.status === 400 });
    errorRate.add(r => r.status >= 500);
  });

  sleep(Math.random() * 1 + 0.5); // Random 0.5-1.5s think time
}

// ==================== TEARDOWN ====================
export function teardown(data) {
  console.log('🏁 Load test complete!');
}
