import http from 'k6/http';
import { check, sleep } from 'k6';
import { Rate, Trend, Counter } from 'k6/metrics';

// Custom metrics
const billCreateDuration = new Trend('bill_create_duration', true);
const errorRate = new Rate('error_rate');
const billsCreated = new Counter('bills_created');

const DIRECT_AUTH = 'http://localhost:8081';
const DIRECT_BILLING = 'http://localhost:8083';
const DIRECT_FARMER = 'http://localhost:8082';

const TEST_USER = {
  mobile: '9022636114',
  password: 'Dev@12345',
};

// Scenario: Create 1000 bills as fast as possible
export const options = {
  scenarios: {
    bill_creation_stress: {
      executor: 'shared-iterations',
      vus: 20,           // 20 concurrent users
      iterations: 500,   // 500 bills total
      maxDuration: '5m',
    },
  },
  thresholds: {
    'bill_create_duration': ['p(95)<3000'],  // 95% under 3s
    'error_rate': ['rate<0.10'],              // Under 10% errors
  },
};

export function setup() {
  // Login
  const loginRes = http.post(
    `${DIRECT_AUTH}/auth/login`,
    JSON.stringify({ mobile: TEST_USER.mobile, password: TEST_USER.password }),
    { headers: { 'Content-Type': 'application/json' } }
  );

  if (loginRes.status !== 200) {
    console.error(`Login failed: ${loginRes.status}`);
    return { cookies: '', farmerId: '' };
  }

  const body = JSON.parse(loginRes.body);
  const accessToken = body?.data?.accessToken;
  const refreshToken = body?.data?.refreshToken;
  let cookieStr = '';
  
  if (accessToken) {
    cookieStr = `accessToken=${accessToken}; refreshToken=${refreshToken || ''}`;
  } else {
    const cookies = loginRes.headers['Set-Cookie'];
    if (Array.isArray(cookies)) {
      cookieStr = cookies.map(c => c.split(';')[0]).join('; ');
    } else if (cookies) {
      cookieStr = cookies.split(';')[0];
    }
  }

  // Get first farmer
  const farmersRes = http.get(`${DIRECT_FARMER}/farmers/search?mobile=${TEST_USER.mobile}`, {
    headers: { 'Cookie': cookieStr },
  });

  let farmerId = '';
  if (farmersRes.status === 200) {
    try {
      const farmerData = JSON.parse(farmersRes.body);
      farmerId = farmerData?.data?.id || farmerData?.id || '';
    } catch(e) {
      console.log('Could not parse farmer response');
    }
  }
  
  // If no farmer found, try listing all
  if (!farmerId) {
    const allFarmers = http.get(`${DIRECT_FARMER}/farmers?page=0&size=1`, {
      headers: { 'Cookie': cookieStr },
    });
    if (allFarmers.status === 200) {
      try {
        const list = JSON.parse(allFarmers.body);
        const content = list?.data?.content || list?.content || [];
        if (content.length > 0) {
          farmerId = content[0].id;
        }
      } catch(e) {}
    }
  }

  console.log(`✅ Setup done. FarmerID: ${farmerId}, Cookie: ${cookieStr.length} chars`);
  return { cookies: cookieStr, farmerId };
}

export default function (data) {
  if (!data.cookies || !data.farmerId) {
    console.error('Missing auth or farmerId, skipping');
    errorRate.add(true);
    return;
  }

  const headers = {
    'Content-Type': 'application/json',
    'Cookie': data.cookies,
  };

  // Random bill data
  const grossWeight = (Math.random() * 500 + 100).toFixed(2);
  const ratePerKg = (Math.random() * 30 + 10).toFixed(2);
  const boxCount = Math.floor(Math.random() * 20) + 1;

  const billPayload = JSON.stringify({
    farmerId: data.farmerId,
    grossWeight: parseFloat(grossWeight),
    pattiWeight: parseFloat((Math.random() * 20).toFixed(2)),
    boxCount: boxCount,
    tutWastage: parseFloat((Math.random() * 5).toFixed(2)),
    ratePerKg: parseFloat(ratePerKg),
    majuri: parseFloat((Math.random() * 100).toFixed(2)),
    vehicleNumber: `MH${Math.floor(Math.random()*99)}-${String.fromCharCode(65+Math.floor(Math.random()*26))}${String.fromCharCode(65+Math.floor(Math.random()*26))}-${Math.floor(Math.random()*9999)}`,
    remark: `Load test bill #${__ITER}`,
  });

  const start = Date.now();
  const res = http.post(`${DIRECT_BILLING}/bills`, billPayload, { headers });
  const duration = Date.now() - start;
  
  billCreateDuration.add(duration);
  
  const ok = check(res, {
    'bill created': (r) => r.status === 200 || r.status === 201,
  });

  if (ok) {
    billsCreated.add(1);
  }
  errorRate.add(!ok);

  if (res.status >= 400) {
    console.log(`❌ Bill creation failed: ${res.status} - ${res.body.substring(0, 200)}`);
  }

  sleep(0.1); // Small delay between bills
}

export function teardown(data) {
  console.log('🏁 Bill creation stress test complete!');
}
