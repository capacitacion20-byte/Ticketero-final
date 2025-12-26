import http from 'k6/http';
import { check, sleep } from 'k6';
import { Rate, Trend } from 'k6/metrics';

// Custom metrics
const errorRate = new Rate('errors');
const spikeResponseTime = new Trend('spike_response_time');

// Spike test configuration
export const options = {
  stages: [
    { duration: '1m', target: 5 },    // Normal load
    { duration: '30s', target: 50 },  // Spike to 50 users
    { duration: '1m', target: 50 },   // Stay at spike
    { duration: '30s', target: 5 },   // Back to normal
    { duration: '1m', target: 0 },    // Ramp down
  ],
  thresholds: {
    http_req_duration: ['p(95)<5000'], // More lenient during spike
    errors: ['rate<0.10'],             // Allow 10% errors during spike
    spike_response_time: ['p(95)<5000'],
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
  const ticketPayload = {
    nationalId: generateNationalId(),
    telefono: Math.random() > 0.5 ? generatePhone() : null,
    branchOffice: 'Sucursal Centro',
    queueType: getRandomQueueType(),
  };

  const start = Date.now();
  const response = http.post(
    `${BASE_URL}/api/tickets`,
    JSON.stringify(ticketPayload),
    {
      headers: { 'Content-Type': 'application/json' },
      timeout: '10s',
    }
  );

  const duration = Date.now() - start;
  spikeResponseTime.add(duration);

  const success = check(response, {
    'spike request successful': (r) => r.status === 201 || r.status === 409, // Accept conflicts
    'response time acceptable': (r) => r.timings.duration < 10000,
  });

  errorRate.add(!success);

  sleep(0.5); // Shorter think time for spike
}

export function handleSummary(data) {
  const timestamp = new Date().toISOString();
  
  return {
    'results/spike-test-summary.json': JSON.stringify({
      timestamp,
      test_type: 'spike',
      metrics: {
        http_req_duration_p95: data.metrics.http_req_duration.values['p(95)'],
        spike_response_time_p95: data.metrics.spike_response_time.values['p(95)'],
        error_rate: data.metrics.errors.values.rate,
        iterations: data.metrics.iterations.values.count,
        vus_max: data.metrics.vus_max.values.max,
      },
      thresholds: data.thresholds,
    }, null, 2),
  };
}