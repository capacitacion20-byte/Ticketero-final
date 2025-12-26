import http from 'k6/http';
import { check, sleep } from 'k6';
import { Rate, Trend } from 'k6/metrics';

// Custom metrics
const errorRate = new Rate('errors');
const soakResponseTime = new Trend('soak_response_time');

// Soak test configuration - 30 minutes at steady load
export const options = {
  stages: [
    { duration: '2m', target: 10 },   // Ramp up
    { duration: '30m', target: 10 },  // Soak at 10 users for 30 minutes
    { duration: '2m', target: 0 },    // Ramp down
  ],
  thresholds: {
    http_req_duration: ['p(95)<3000'],
    errors: ['rate<0.05'],
    soak_response_time: ['p(95)<3000'],
  },
};

const BASE_URL = __ENV.BASE_URL || 'http://localhost:8080';

function generateNationalId() {
  return `${Math.floor(Math.random() * 99999999)}-${Math.floor(Math.random() * 9)}`;
}

function generatePhone() {
  return `+569${Math.floor(Math.random() * 100000000).toString().padStart(8, '0')}`;
}

function getRandomQueueType() {
  const types = ['CAJA', 'PERSONAL_BANKER', 'EMPRESAS', 'GERENCIA'];
  return types[Math.floor(Math.random() * types.length)];
}

export default function () {
  // Mix of operations to simulate real usage
  const operations = [
    () => createTicket(),
    () => checkPosition(),
    () => getDashboard(),
    () => getAdvisorStats(),
  ];

  // Weighted selection (70% create, 20% check, 10% admin)
  const weights = [0.7, 0.9, 0.95, 1.0];
  const rand = Math.random();
  let selectedOp = 0;
  
  for (let i = 0; i < weights.length; i++) {
    if (rand <= weights[i]) {
      selectedOp = i;
      break;
    }
  }

  operations[selectedOp]();
  sleep(2); // Realistic think time
}

function createTicket() {
  const ticketPayload = {
    nationalId: generateNationalId(),
    telefono: Math.random() > 0.3 ? generatePhone() : null,
    branchOffice: 'Sucursal Centro',
    queueType: getRandomQueueType(),
  };

  const start = Date.now();
  const response = http.post(
    `${BASE_URL}/api/tickets`,
    JSON.stringify(ticketPayload),
    {
      headers: { 'Content-Type': 'application/json' },
    }
  );

  const duration = Date.now() - start;
  soakResponseTime.add(duration);

  const success = check(response, {
    'create ticket success': (r) => r.status === 201 || r.status === 409,
  });

  errorRate.add(!success);
}

function checkPosition() {
  // Generate a likely ticket number
  const prefixes = ['C', 'P', 'E', 'G'];
  const prefix = prefixes[Math.floor(Math.random() * prefixes.length)];
  const number = `${prefix}${Math.floor(Math.random() * 50) + 1}`;

  const response = http.get(`${BASE_URL}/api/tickets/${number}/position`);
  
  check(response, {
    'position check handled': (r) => r.status === 200 || r.status === 404,
  });
}

function getDashboard() {
  const response = http.get(`${BASE_URL}/api/admin/dashboard`);
  
  check(response, {
    'dashboard success': (r) => r.status === 200,
  });
}

function getAdvisorStats() {
  const response = http.get(`${BASE_URL}/api/admin/advisors/stats`);
  
  check(response, {
    'advisor stats success': (r) => r.status === 200,
  });
}

export function handleSummary(data) {
  const timestamp = new Date().toISOString();
  
  return {
    'results/soak-test-summary.json': JSON.stringify({
      timestamp,
      test_type: 'soak',
      duration_minutes: 34, // 2+30+2
      metrics: {
        http_req_duration_p95: data.metrics.http_req_duration.values['p(95)'],
        soak_response_time_p95: data.metrics.soak_response_time.values['p(95)'],
        error_rate: data.metrics.errors.values.rate,
        iterations: data.metrics.iterations.values.count,
        vus_max: data.metrics.vus_max.values.max,
        data_received: data.metrics.data_received.values.count,
        data_sent: data.metrics.data_sent.values.count,
      },
      thresholds: data.thresholds,
    }, null, 2),
  };
}