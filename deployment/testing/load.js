import http from 'k6/http';
import { check, sleep } from 'k6';

if (!__ENV.BASE_URL || !__ENV.BASE_URL.startsWith('https://')) {
  throw new Error('BASE_URL must be the HTTPS testing origin. Never target production.');
}
const baseUrl = __ENV.BASE_URL.replace(/\/$/, '');

export const options = {
  stages: [
    { duration: '15s', target: 5 },
    { duration: '30s', target: 10 },
    { duration: '15s', target: 0 },
  ],
  thresholds: {
    http_req_failed: ['rate<0.01'],
    http_req_duration: ['p(95)<800'],
    checks: ['rate>0.99'],
  },
};

export default function () {
  const responses = http.batch([
    ['GET', `${baseUrl}/api/products?page=0&size=12`, null, { tags: { name: 'catalog' } }],
    ['GET', `${baseUrl}/api/categories?page=0&size=100`, null, { tags: { name: 'categories' } }],
  ]);
  for (const response of responses) {
    check(response, { 'HTTP 200': (result) => result.status === 200 });
  }
  sleep(1);
}
