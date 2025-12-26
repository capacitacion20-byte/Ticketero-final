#!/bin/bash

# Availability Test Script
# Validates RNF-06: Uptime ≥ 99.9% under load

set -e

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
PROJECT_DIR="$(cd "$SCRIPT_DIR/.." && pwd)"
RESULTS_DIR="$PROJECT_DIR/results"
TIMESTAMP=$(date +"%Y%m%d_%H%M%S")

BASE_URL="${BASE_URL:-http://localhost:8080}"
TEST_DURATION="${TEST_DURATION:-600}" # 10 minutes default
CHECK_INTERVAL="${CHECK_INTERVAL:-5}"  # Check every 5 seconds
UPTIME_THRESHOLD="${UPTIME_THRESHOLD:-99.9}"

echo "=== AVAILABILITY TEST ==="
echo "Base URL: $BASE_URL"
echo "Test Duration: ${TEST_DURATION}s"
echo "Check Interval: ${CHECK_INTERVAL}s"
echo "Uptime Threshold: ${UPTIME_THRESHOLD}%"
echo "========================="

mkdir -p "$RESULTS_DIR"

# Initialize counters
TOTAL_CHECKS=0
SUCCESSFUL_CHECKS=0
FAILED_CHECKS=0
START_TIME=$(date +%s)
END_TIME=$((START_TIME + TEST_DURATION))

# Log file for detailed results
LOG_FILE="$RESULTS_DIR/availability-test-$TIMESTAMP.log"
echo "timestamp,status,response_time_ms,error" > "$LOG_FILE"

echo "Starting availability monitoring for ${TEST_DURATION}s..."

# Generate background load
echo "Starting background load..."
for i in $(seq 1 5); do
    (
        while [ $(date +%s) -lt $END_TIME ]; do
            curl -s -X POST "$BASE_URL/api/tickets" \
                -H "Content-Type: application/json" \
                -d "{
                    \"nationalId\": \"$((RANDOM % 99999999))-9\",
                    \"branchOffice\": \"Sucursal Centro\",
                    \"queueType\": \"CAJA\"
                }" > /dev/null 2>&1
            sleep 2
        done
    ) &
done

# Monitor availability
while [ $(date +%s) -lt $END_TIME ]; do
    CURRENT_TIME=$(date +%s)
    TIMESTAMP_LOG=$(date -Iseconds)
    
    # Measure response time
    START_REQUEST=$(date +%s%3N)
    
    if curl -f -s "$BASE_URL/api/tickets/health" > /dev/null 2>&1; then
        END_REQUEST=$(date +%s%3N)
        RESPONSE_TIME=$((END_REQUEST - START_REQUEST))
        SUCCESSFUL_CHECKS=$((SUCCESSFUL_CHECKS + 1))
        echo "$TIMESTAMP_LOG,UP,$RESPONSE_TIME," >> "$LOG_FILE"
        echo -n "✓"
    else
        FAILED_CHECKS=$((FAILED_CHECKS + 1))
        echo "$TIMESTAMP_LOG,DOWN,0,health_check_failed" >> "$LOG_FILE"
        echo -n "✗"
    fi
    
    TOTAL_CHECKS=$((TOTAL_CHECKS + 1))
    
    # Progress indicator
    if [ $((TOTAL_CHECKS % 20)) -eq 0 ]; then
        ELAPSED=$((CURRENT_TIME - START_TIME))
        REMAINING=$((TEST_DURATION - ELAPSED))
        echo " (${ELAPSED}s elapsed, ${REMAINING}s remaining)"
    fi
    
    sleep $CHECK_INTERVAL
done

echo ""

# Stop background load
jobs -p | xargs -r kill 2>/dev/null || true

# Calculate availability
if [ $TOTAL_CHECKS -gt 0 ]; then
    AVAILABILITY=$(echo "scale=2; $SUCCESSFUL_CHECKS * 100 / $TOTAL_CHECKS" | bc -l)
else
    AVAILABILITY=0
fi

# Calculate average response time
if [ $SUCCESSFUL_CHECKS -gt 0 ]; then
    AVG_RESPONSE_TIME=$(awk -F',' '$2=="UP" {sum+=$3; count++} END {if(count>0) print sum/count; else print 0}' "$LOG_FILE")
else
    AVG_RESPONSE_TIME=0
fi

# Determine result
if (( $(echo "$AVAILABILITY >= $UPTIME_THRESHOLD" | bc -l) )); then
    AVAILABILITY_RESULT="PASS"
    echo "✓ RNF-06 PASSED: Availability (${AVAILABILITY}%) ≥ ${UPTIME_THRESHOLD}%"
else
    AVAILABILITY_RESULT="FAIL"
    echo "✗ RNF-06 FAILED: Availability (${AVAILABILITY}%) < ${UPTIME_THRESHOLD}%"
fi

# Save results
cat > "$RESULTS_DIR/availability-test-$TIMESTAMP.json" << EOF
{
    "timestamp": "$(date -Iseconds)",
    "test_type": "availability",
    "configuration": {
        "test_duration_seconds": $TEST_DURATION,
        "check_interval_seconds": $CHECK_INTERVAL,
        "uptime_threshold_percent": $UPTIME_THRESHOLD
    },
    "results": {
        "total_checks": $TOTAL_CHECKS,
        "successful_checks": $SUCCESSFUL_CHECKS,
        "failed_checks": $FAILED_CHECKS,
        "availability_percent": $AVAILABILITY,
        "average_response_time_ms": $AVG_RESPONSE_TIME,
        "result": "$AVAILABILITY_RESULT"
    }
}
EOF

echo ""
echo "=== AVAILABILITY TEST SUMMARY ==="
echo "Total Checks: $TOTAL_CHECKS"
echo "Successful: $SUCCESSFUL_CHECKS"
echo "Failed: $FAILED_CHECKS"
echo "Availability: ${AVAILABILITY}%"
echo "Avg Response Time: ${AVG_RESPONSE_TIME}ms"
echo "Result: $AVAILABILITY_RESULT"
echo "Detailed log: $LOG_FILE"
echo "=============================="

if [ "$AVAILABILITY_RESULT" = "PASS" ]; then
    exit 0
else
    exit 1
fi