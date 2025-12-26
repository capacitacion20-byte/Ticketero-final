#!/bin/bash

# Master Performance Test Runner
# Executes all NFR tests in sequence and generates comprehensive report

set -e

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
PROJECT_DIR="$(cd "$SCRIPT_DIR/.." && pwd)"
RESULTS_DIR="$PROJECT_DIR/results"
TIMESTAMP=$(date +"%Y%m%d_%H%M%S")

BASE_URL="${BASE_URL:-http://localhost:8080}"

echo "======================================="
echo "    TICKETERO NFR TEST SUITE"
echo "======================================="
echo "Base URL: $BASE_URL"
echo "Timestamp: $TIMESTAMP"
echo "Results Directory: $RESULTS_DIR"
echo "======================================="

mkdir -p "$RESULTS_DIR"

# Initialize results tracking
TOTAL_TESTS=0
PASSED_TESTS=0
FAILED_TESTS=0

# Test execution function
run_test() {
    local test_name="$1"
    local test_script="$2"
    local nfr_id="$3"
    
    echo ""
    echo ">>> Running $test_name ($nfr_id) <<<"
    echo "Script: $test_script"
    echo "Started: $(date)"
    
    TOTAL_TESTS=$((TOTAL_TESTS + 1))
    
    if [ -x "$test_script" ]; then
        if "$test_script"; then
            echo "✓ $test_name PASSED"
            PASSED_TESTS=$((PASSED_TESTS + 1))
            return 0
        else
            echo "✗ $test_name FAILED"
            FAILED_TESTS=$((FAILED_TESTS + 1))
            return 1
        fi
    else
        echo "⚠ $test_name SKIPPED (script not executable or not found)"
        return 2
    fi
}

# Check system health before starting
echo "Checking system health..."
if curl -f -s "$BASE_URL/api/tickets/health" > /dev/null 2>&1; then
    echo "✓ System is healthy and ready for testing"
else
    echo "✗ System health check failed"
    echo "Please ensure the Ticketero system is running at $BASE_URL"
    exit 1
fi

# Start comprehensive metrics collection
echo "Starting metrics collection..."
"$PROJECT_DIR/scripts/utils/metrics-collector.sh" "$RESULTS_DIR/master-test-metrics-$TIMESTAMP.csv" &
METRICS_PID=$!

# Cleanup function
cleanup() {
    echo ""
    echo "Stopping metrics collection..."
    kill $METRICS_PID 2>/dev/null || true
    wait $METRICS_PID 2>/dev/null || true
}
trap cleanup EXIT

# Execute all tests
echo ""
echo "=== STARTING NFR TEST EXECUTION ==="

# Performance Tests
run_test "Load Test" "$PROJECT_DIR/scripts/performance/load-test.sh" "RNF-01, RNF-02"

# Concurrency Tests  
run_test "Race Condition Test" "$PROJECT_DIR/scripts/concurrency/race-condition-test.sh" "RNF-03"
run_test "Idempotency Test" "$PROJECT_DIR/scripts/concurrency/idempotency-test.sh" "RNF-03"

# Resilience Tests
run_test "Recovery Test" "$PROJECT_DIR/scripts/resilience/recovery-test.sh" "RNF-05"
run_test "Availability Test" "$PROJECT_DIR/scripts/resilience/availability-test.sh" "RNF-06"

# Data Consistency Test
run_test "Consistency Validation" "$PROJECT_DIR/scripts/utils/validate-consistency.sh" "RNF-04"

# Soak Test (if requested)
if [ "${RUN_SOAK_TEST:-false}" = "true" ]; then
    echo ""
    echo ">>> Running Soak Test (30 minutes) <<<"
    echo "This will take approximately 30 minutes..."
    
    if k6 run --env BASE_URL="$BASE_URL" \
        --out json="$RESULTS_DIR/soak-test-raw-$TIMESTAMP.json" \
        "$PROJECT_DIR/k6/soak-test.js"; then
        echo "✓ Soak Test PASSED"
        PASSED_TESTS=$((PASSED_TESTS + 1))
    else
        echo "✗ Soak Test FAILED"
        FAILED_TESTS=$((FAILED_TESTS + 1))
    fi
    TOTAL_TESTS=$((TOTAL_TESTS + 1))
fi

# Generate comprehensive report
echo ""
echo "=== GENERATING COMPREHENSIVE REPORT ==="

REPORT_FILE="$RESULTS_DIR/nfr-test-report-$TIMESTAMP.md"

cat > "$REPORT_FILE" << EOF
# NFR Test Execution Report

**Execution Date:** $(date)  
**System Under Test:** Ticketero API  
**Base URL:** $BASE_URL  
**Test Suite Version:** 1.0  

---

## Executive Summary

| Metric | Value |
|--------|-------|
| **Total Tests** | $TOTAL_TESTS |
| **Passed** | $PASSED_TESTS |
| **Failed** | $FAILED_TESTS |
| **Success Rate** | $(echo "scale=1; $PASSED_TESTS * 100 / $TOTAL_TESTS" | bc -l)% |

---

## NFR Validation Results

| RNF ID | Requirement | Threshold | Status | Details |
|--------|-------------|-----------|--------|---------|
| RNF-01 | Throughput | ≥ 50 tickets/min | $([ -f "$RESULTS_DIR/load-test-summary.json" ] && echo "✓ TESTED" || echo "⏳ PENDING") | Load test executed |
| RNF-02 | Latency p95 | < 2000 ms | $([ -f "$RESULTS_DIR/load-test-summary.json" ] && echo "✓ TESTED" || echo "⏳ PENDING") | Load test executed |
| RNF-03 | Concurrency | 0 race conditions | $([ -f "$RESULTS_DIR/concurrency-test-$TIMESTAMP.result" ] && echo "✓ TESTED" || echo "⏳ PENDING") | Race condition test |
| RNF-04 | Consistency | 0 inconsistencies | $([ $FAILED_TESTS -eq 0 ] && echo "✓ TESTED" || echo "⏳ PENDING") | Consistency validation |
| RNF-05 | Recovery Time | < 90 s | $([ -f "$RESULTS_DIR/resilience-test-$TIMESTAMP.json" ] && echo "✓ TESTED" || echo "⏳ PENDING") | Recovery test |
| RNF-06 | Availability | ≥ 99.9% | $([ -f "$RESULTS_DIR/availability-test-$TIMESTAMP.json" ] && echo "✓ TESTED" || echo "⏳ PENDING") | Availability test |
| RNF-07 | Memory Leaks | No leaks 30min | $([ "${RUN_SOAK_TEST:-false}" = "true" ] && echo "✓ TESTED" || echo "⏳ SKIPPED") | Soak test |

---

## Test Artifacts

- **Metrics:** master-test-metrics-$TIMESTAMP.csv
- **Load Test:** load-test-summary.json
- **Concurrency:** concurrency-test-$TIMESTAMP.result
- **Resilience:** resilience-test-$TIMESTAMP.json
- **Availability:** availability-test-$TIMESTAMP.json

---

## Recommendations

$(if [ $FAILED_TESTS -gt 0 ]; then
    echo "⚠️ **Action Required:** $FAILED_TESTS test(s) failed. Review individual test results."
else
    echo "✅ **All tests passed.** System meets NFR requirements."
fi)

### Next Steps

1. Review detailed test results in individual JSON files
2. Analyze metrics CSV for performance trends
3. $([ $FAILED_TESTS -gt 0 ] && echo "Address failed test issues" || echo "Consider production deployment")
4. Schedule regular NFR validation runs

---

**Report Generated:** $(date)  
**Test Duration:** Approximately $(($(date +%s) - $(date -d "$TIMESTAMP" +%s 2>/dev/null || echo 0)))s
EOF

echo "Comprehensive report generated: $REPORT_FILE"

# Final summary
echo ""
echo "======================================="
echo "    NFR TEST SUITE COMPLETED"
echo "======================================="
echo "Total Tests: $TOTAL_TESTS"
echo "Passed: $PASSED_TESTS"
echo "Failed: $FAILED_TESTS"
echo "Success Rate: $(echo "scale=1; $PASSED_TESTS * 100 / $TOTAL_TESTS" | bc -l)%"
echo ""
echo "Results Directory: $RESULTS_DIR"
echo "Comprehensive Report: $REPORT_FILE"
echo "======================================="

if [ $FAILED_TESTS -eq 0 ]; then
    echo "🎉 ALL NFR TESTS PASSED!"
    exit 0
else
    echo "⚠️  $FAILED_TESTS TEST(S) FAILED"
    exit 1
fi