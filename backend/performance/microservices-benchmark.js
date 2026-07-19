/**
 * k6 Performance Test - Microservices Benchmark
 * Targets the API Gateway to measure end-to-end latency across all services.
 */

import http from 'k6/http';
import { check, sleep } from 'k6';
import { Rate, Trend } from 'k6/metrics';

// Custom metrics for each service
const analyticsTrend = new Trend('latency_analytics');
const billingTrend = new Trend('latency_billing');
const identityTrend = new Trend('latency_identity');
const farmerTrend = new Trend('latency_farmer');
const errorRate = new Rate('errors');

export const options = {
    stages: [
        { duration: '30s', target: 20 },  // Ramp up
        { duration: '1m', target: 50 },   // Sustained load
        { duration: '30s', target: 0 },   // Ramp down
    ],
    thresholds: {
        'latency_analytics': ['p(95)<200'],  // Analytics goal: 95% under 200ms
        'latency_billing': ['p(95)<300'],
        'latency_identity': ['p(95)<150'],
        'errors': ['rate<0.01'],             // Error rate under 1%
    },
};

const BASE_URL = 'http://gateway:8080/api';

export function setup() {
    // Login to get session (Backend uses HttpOnly cookies)
    const loginRes = http.post(`${BASE_URL}/auth/login`, JSON.stringify({
        mobile: '9876543210',
        password: 'Test@1234'
    }), { headers: { 'Content-Type': 'application/json' } });

    // In a real k6 test with cookies, they are managed automatically if using http.cookieJar()
    return { cookies: loginRes.cookies };
}

export default function (data) {
    // 1. Identity Service Check (/api/auth/me)
    const authStart = Date.now();
    const authRes = http.get(`${BASE_URL}/auth/me`);
    identityTrend.add(Date.now() - authStart);
    check(authRes, { 'auth status 200': (r) => r.status === 200 });

    // 2. Farmer Service Check (/api/farmers)
    const farmerStart = Date.now();
    const farmerRes = http.get(`${BASE_URL}/farmers?page=0&size=10`);
    farmerTrend.add(Date.now() - farmerStart);
    check(farmerRes, { 'farmer status 200': (r) => r.status === 200 });

    // 3. Billing Service Check (/api/bills/recent)
    const billingStart = Date.now();
    const billingRes = http.get(`${BASE_URL}/bills/recent?limit=5`);
    billingTrend.add(Date.now() - billingStart);
    check(billingRes, { 'billing status 200': (r) => r.status === 200 });

    // 4. Analytics Service Check (/api/reports/available-months)
    const analyticsStart = Date.now();
    const analyticsRes = http.get(`${BASE_URL}/reports/available-months`);
    analyticsTrend.add(Date.now() - analyticsStart);
    check(analyticsRes, {
        'analytics status 200': (r) => r.status === 200,
        'analytics fast response': (r) => r.timings.duration < 200
    });

    errorRate.add(authRes.status !== 200 || farmerRes.status !== 200 || billingRes.status !== 200 || analyticsRes.status !== 200);

    sleep(1);
}
