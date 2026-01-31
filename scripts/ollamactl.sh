#!/bin/bash
#
# Ollama management script for quotive-ai
# Usage: ./scripts/ollamactl.sh [start|stop|status|benchmark|tiers|inspect]
#
set -e

# =============================================================================
# MEMORY TIER PRESETS
# =============================================================================
# Choose based on how much RAM you can spare for Ollama.
# Model footprint: llama3.2:3b (2GB) + mxbai-embed-large (0.7GB) = ~2.7GB base
# Each parallel slot adds ~150MB overhead.
#
#   Tier      RAM     Parallel   Models   Notes
#   ────────────────────────────────────────────────────────────────
#   minimal   4GB     4          1        Just labeling, tight fit
#   light     8GB     6          2        Both models, moderate queuing
#   balanced  16GB    12         2        Good throughput, some headroom
#   turbo     24GB+   16         2        Match app concurrency fully
# =============================================================================

# Tier configurations: parallel,models,keep_alive
# Using functions instead of associative arrays for bash 3.2 compatibility (macOS)
get_tier_config() {
    case "$1" in
        minimal)  echo "4,1,5m" ;;
        light)    echo "6,2,15m" ;;
        balanced) echo "12,2,30m" ;;
        turbo)    echo "16,2,1h" ;;
        *)        echo "" ;;
    esac
}

# Default tier
DEFAULT_TIER="balanced"

# Colors
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
CYAN='\033[0;36m'
NC='\033[0m' # No Color

show_help() {
    cat << 'EOF'
Ollama Management for quotive-ai

USAGE:
    ./scripts/ollamactl.sh <command> [options]

COMMANDS:
    start       Start Ollama with tuned settings
    stop        Stop Ollama gracefully
    status      Show running configuration and memory
    inspect     Show current RAM availability and recommended tier
    benchmark   Run a quick throughput test
    tiers       Show available memory tier presets
    help        Show this help

OPTIONS (for start):
    --tier T        Use preset: minimal, light, balanced, turbo (default: balanced)
    --parallel N    Override concurrent requests
    --models N      Override max loaded models
    --keep-alive T  Override model keep-alive time

MEMORY TIERS:
    minimal     4GB spare   →  parallel=4,  single model, tight
    light       8GB spare   →  parallel=6,  both models, moderate queuing
    balanced    16GB spare  →  parallel=12, both models, good throughput
    turbo       24GB+ spare →  parallel=16, matches app concurrency fully

EXAMPLES:
    ./scripts/ollamactl.sh inspect                  # Check RAM and get recommendation
    ./scripts/ollamactl.sh start                    # Start with balanced tier
    ./scripts/ollamactl.sh start --tier minimal     # Low memory mode
    ./scripts/ollamactl.sh start --tier turbo       # Maximum throughput
    ./scripts/ollamactl.sh start --parallel 8       # Custom parallelism
EOF
}

show_tiers() {
    echo -e "${BLUE}=== Memory Tier Presets ===${NC}"
    echo ""
    echo "Choose based on RAM you can spare for Ollama:"
    echo ""
    printf "  ${CYAN}%-12s${NC} %-10s %-10s %-8s %s\n" "TIER" "RAM" "PARALLEL" "MODELS" "NOTES"
    echo "  ─────────────────────────────────────────────────────────────────"
    printf "  %-12s %-10s %-10s %-8s %s\n" "minimal" "~4GB" "4" "1" "Labeling only, tight fit"
    printf "  %-12s %-10s %-10s %-8s %s\n" "light" "~8GB" "6" "2" "Both models, some queuing"
    printf "  %-12s %-10s %-10s %-8s %s\n" "balanced" "~16GB" "12" "2" "Good throughput (default)"
    printf "  %-12s %-10s %-10s %-8s %s\n" "turbo" "~24GB+" "16" "2" "Matches app concurrency"
    echo ""
    echo "Usage: ./scripts/ollamactl.sh start --tier <name>"
    echo ""
    echo -e "${BLUE}Memory math:${NC}"
    echo "  Base: llama3.2:3b (2GB) + mxbai-embed-large (0.7GB) = 2.7GB"
    echo "  + ~150MB per parallel slot"
    echo "  + ~200MB Ollama overhead"
    echo ""
    echo "  Example at parallel=12: 2.7 + 0.2 + (12 × 0.15) = ~4.7GB for models"
    echo "  Remaining headroom used for context buffers and system."
}

inspect_memory() {
    echo -e "${BLUE}=== System Memory Inspection ===${NC}"
    echo ""

    # Show Ollama status
    if pgrep -x ollama > /dev/null; then
        echo -e "${GREEN}Ollama running${NC} (PID: $(pgrep -x ollama | head -1))"
    else
        echo -e "${YELLOW}Ollama not running${NC}"
    fi
    echo ""

    if [[ "$(uname)" != "Darwin" ]]; then
        echo -e "${YELLOW}Memory inspection optimized for macOS.${NC}"
        echo "On Linux, use: free -h"
        return 1
    fi

    # Get total physical memory
    local total_bytes=$(sysctl -n hw.memsize)
    local total_gb=$(echo "scale=1; $total_bytes / 1024 / 1024 / 1024" | bc)

    # Get memory pressure and usage via vm_stat
    local page_size=$(pagesize)
    local vm_stats=$(vm_stat)

    # Parse vm_stat output (values are in pages)
    local pages_free=$(echo "$vm_stats" | grep "Pages free" | awk '{print $3}' | tr -d '.')
    local pages_inactive=$(echo "$vm_stats" | grep "Pages inactive" | awk '{print $3}' | tr -d '.')
    local pages_purgeable=$(echo "$vm_stats" | grep "Pages purgeable" | awk '{print $3}' | tr -d '.')
    local pages_wired=$(echo "$vm_stats" | grep "Pages wired" | awk '{print $4}' | tr -d '.')
    local pages_compressed=$(echo "$vm_stats" | grep "Pages occupied by compressor" | awk '{print $5}' | tr -d '.')

    # Calculate available memory (free + inactive + purgeable is reclaimable)
    local available_pages=$((pages_free + pages_inactive + pages_purgeable))
    local available_gb=$(echo "scale=1; $available_pages * $page_size / 1024 / 1024 / 1024" | bc)

    # Calculate used memory
    local used_gb=$(echo "scale=1; $total_gb - $available_gb" | bc)

    # Memory pressure indicator (multiply first to avoid truncation)
    local pressure_pct=$(echo "scale=0; $used_gb * 100 / $total_gb" | bc)

    echo -e "${CYAN}Total RAM:${NC}      ${total_gb} GB"
    echo -e "${CYAN}Used:${NC}           ${used_gb} GB"
    echo -e "${CYAN}Available:${NC}      ${available_gb} GB"
    echo ""

    # Determine pressure level and color
    local pressure_color=$GREEN
    local pressure_label="Low"
    if [[ $pressure_pct -gt 80 ]]; then
        pressure_color=$RED
        pressure_label="High"
    elif [[ $pressure_pct -gt 60 ]]; then
        pressure_color=$YELLOW
        pressure_label="Moderate"
    fi

    echo -e "${CYAN}Memory Pressure:${NC} ${pressure_color}${pressure_label}${NC} (${pressure_pct}% used)"
    echo ""

    # Recommend a tier based on available memory
    echo -e "${BLUE}=== Tier Recommendation ===${NC}"
    echo ""

    local recommended_tier=""
    local available_int=$(echo "$available_gb" | cut -d. -f1)

    if [[ $available_int -ge 24 ]]; then
        recommended_tier="turbo"
        echo -e "  With ${GREEN}${available_gb} GB${NC} available, you can run ${CYAN}turbo${NC} tier."
        echo "  This matches your app's full concurrency (parallel=16)."
    elif [[ $available_int -ge 16 ]]; then
        recommended_tier="balanced"
        echo -e "  With ${GREEN}${available_gb} GB${NC} available, ${CYAN}balanced${NC} tier is ideal."
        echo "  Good throughput with comfortable headroom (parallel=12)."
    elif [[ $available_int -ge 8 ]]; then
        recommended_tier="light"
        echo -e "  With ${YELLOW}${available_gb} GB${NC} available, use ${CYAN}light${NC} tier."
        echo "  Both models loaded, moderate parallelism (parallel=6)."
    elif [[ $available_int -ge 4 ]]; then
        recommended_tier="minimal"
        echo -e "  With ${YELLOW}${available_gb} GB${NC} available, use ${CYAN}minimal${NC} tier."
        echo "  Labeling model only, conservative parallelism (parallel=4)."
    else
        echo -e "  ${RED}Warning:${NC} Only ${available_gb} GB available."
        echo "  Consider closing applications before running Ollama."
        echo "  Minimum recommended: 4 GB spare."
    fi

    echo ""
    if [[ -n "$recommended_tier" ]]; then
        echo -e "  ${CYAN}Quick start:${NC} ./scripts/ollamactl.sh start --tier $recommended_tier"
    fi
    echo ""

    # Show what's using memory (top 5 processes, macOS compatible)
    echo -e "${BLUE}=== Top Memory Consumers ===${NC}"
    echo ""
    printf "  %-8s %-8s %s\n" "MEM%" "PID" "COMMAND"
    echo "  ────────────────────────────────────────"
    ps -arcwwwxo pid,%mem,comm | head -6 | tail -5 | while read pid mem cmd; do
        printf "  %-8s %-8s %s\n" "${mem}%" "$pid" "$cmd"
    done
}

start_ollama() {
    local tier=$DEFAULT_TIER
    local parallel=""
    local models=""
    local keep_alive=""

    # Parse options
    while [[ $# -gt 0 ]]; do
        case $1 in
            --tier) tier="$2"; shift 2 ;;
            --parallel) parallel="$2"; shift 2 ;;
            --models) models="$2"; shift 2 ;;
            --keep-alive) keep_alive="$2"; shift 2 ;;
            *) shift ;;
        esac
    done

    # Validate tier and get config
    local tier_config=$(get_tier_config "$tier")
    if [[ -z "$tier_config" ]]; then
        echo -e "${RED}Unknown tier: $tier${NC}"
        echo "Available: minimal, light, balanced, turbo"
        exit 1
    fi

    # Parse tier defaults
    IFS=',' read -r tier_parallel tier_models tier_keep_alive <<< "$tier_config"

    # Apply overrides or use tier defaults
    parallel="${parallel:-$tier_parallel}"
    models="${models:-$tier_models}"
    keep_alive="${keep_alive:-$tier_keep_alive}"

    # Check if already running
    if pgrep -x ollama > /dev/null; then
        echo -e "${YELLOW}Ollama is already running.${NC}"
        echo "Run './scripts/ollamactl.sh stop' first, or use status to see current config."
        exit 1
    fi

    echo -e "${BLUE}Starting Ollama with ${CYAN}$tier${BLUE} tier...${NC}"
    echo ""
    echo "  OLLAMA_NUM_PARALLEL=$parallel"
    echo "  OLLAMA_MAX_LOADED_MODELS=$models"
    echo "  OLLAMA_KEEP_ALIVE=$keep_alive"
    echo ""

    # Export and start
    export OLLAMA_NUM_PARALLEL=$parallel
    export OLLAMA_MAX_LOADED_MODELS=$models
    export OLLAMA_KEEP_ALIVE=$keep_alive

    # Start in background, redirect output
    nohup ollama serve > /tmp/ollama.log 2>&1 &

    # Wait for startup
    echo -n "Waiting for Ollama to start"
    for i in {1..10}; do
        if curl -s http://localhost:11434/api/tags > /dev/null 2>&1; then
            echo ""
            echo -e "${GREEN}Ollama started successfully!${NC}"
            echo ""
            echo "Logs: /tmp/ollama.log"
            return 0
        fi
        echo -n "."
        sleep 1
    done

    echo ""
    echo -e "${RED}Ollama failed to start. Check /tmp/ollama.log${NC}"
    exit 1
}

stop_ollama() {
    if ! pgrep -x ollama > /dev/null; then
        echo -e "${YELLOW}Ollama is not running.${NC}"
        return 0
    fi

    # Check if running as Homebrew service (launchd will respawn if we just pkill)
    if launchctl list 2>/dev/null | grep -q "homebrew.mxcl.ollama"; then
        echo -e "${BLUE}Stopping Ollama (Homebrew service)...${NC}"
        brew services stop ollama 2>/dev/null

        # Wait for shutdown
        for i in {1..5}; do
            if ! pgrep -x ollama > /dev/null; then
                echo -e "${GREEN}Ollama service stopped.${NC}"
                return 0
            fi
            sleep 1
        done

        # Service didn't stop cleanly, force kill
        echo -e "${YELLOW}Service slow to stop, force killing...${NC}"
        pkill -9 ollama 2>/dev/null || true
        echo -e "${GREEN}Ollama stopped.${NC}"
    else
        # Not a service, just kill the process
        echo -e "${BLUE}Stopping Ollama...${NC}"
        pkill ollama

        # Wait for shutdown
        for i in {1..5}; do
            if ! pgrep -x ollama > /dev/null; then
                echo -e "${GREEN}Ollama stopped.${NC}"
                return 0
            fi
            sleep 1
        done

        echo -e "${YELLOW}Force killing...${NC}"
        pkill -9 ollama 2>/dev/null || true
        echo -e "${GREEN}Ollama stopped.${NC}"
    fi
}

show_status() {
    echo -e "${BLUE}=== Ollama Status ===${NC}"
    echo ""

    # Check if running
    if ! pgrep -x ollama > /dev/null; then
        echo -e "${RED}Ollama is not running.${NC}"
        echo ""
        echo "Start with: ./scripts/ollamactl.sh start"
        return 1
    fi

    echo -e "${GREEN}Ollama is running${NC} (PID: $(pgrep -x ollama))"
    echo ""

    # Show environment (from process)
    echo -e "${BLUE}Environment:${NC}"
    echo "  OLLAMA_NUM_PARALLEL=${OLLAMA_NUM_PARALLEL:-<not set>}"
    echo ""

    # Show loaded models
    echo -e "${BLUE}Loaded Models:${NC}"
    local models=$(ollama ps 2>/dev/null)
    if [[ -z "$models" || "$models" == "NAME"* && $(echo "$models" | wc -l) -eq 1 ]]; then
        echo "  (none currently loaded)"
    else
        echo "$models" | sed 's/^/  /'
    fi
    echo ""

    # Show available models
    echo -e "${BLUE}Available Models:${NC}"
    ollama list 2>/dev/null | sed 's/^/  /'
    echo ""

    # Memory summary (macOS)
    if [[ "$(uname)" == "Darwin" ]]; then
        echo -e "${BLUE}Memory:${NC}"
        local mem_info=$(vm_stat | grep -E "Pages (free|active|inactive|wired)" | head -4)
        local page_size=$(pagesize)
        local free=$(echo "$mem_info" | grep "free" | awk '{print $3}' | tr -d '.')
        local active=$(echo "$mem_info" | grep "Pages active" | awk '{print $3}' | tr -d '.')

        # Rough available memory calculation
        local free_gb=$(echo "scale=1; $free * $page_size / 1024 / 1024 / 1024" | bc 2>/dev/null || echo "?")
        echo "  Free: ~${free_gb}GB"
        echo ""
        echo "  For detailed pressure: Activity Monitor > Memory tab"
    fi
}

run_benchmark() {
    echo -e "${BLUE}=== Ollama Benchmark ===${NC}"
    echo ""

    if ! pgrep -x ollama > /dev/null; then
        echo -e "${RED}Ollama is not running. Start it first.${NC}"
        exit 1
    fi

    local model="llama3.2:3b"
    local prompt="Classify this quote's mood in one word: 'The only way to do great work is to love what you do.'"
    local requests_per_test=20

    # Warm up
    echo "Warming up model..."
    curl -s http://localhost:11434/api/generate \
        -d "{\"model\": \"$model\", \"prompt\": \"Say ready\", \"stream\": false}" \
        > /dev/null
    echo ""

    # === Throughput Ceiling Test ===
    echo -e "${BLUE}=== Finding Throughput Ceiling ===${NC}"
    echo "Testing $requests_per_test requests at different parallelism levels..."
    echo ""

    local best_parallel=1
    local best_throughput=0
    local results=""

    for parallel in 1 4 8 12 16; do
        # Warm up between tests
        curl -s http://localhost:11434/api/generate \
            -d "{\"model\": \"$model\", \"prompt\": \"Say OK\", \"stream\": false}" \
            > /dev/null

        local start=$(date +%s.%N)

        # Run requests in batches of $parallel
        local batches=$((requests_per_test / parallel))
        for batch in $(seq 1 $batches); do
            for i in $(seq 1 $parallel); do
                curl -s http://localhost:11434/api/generate \
                    -d "{\"model\": \"$model\", \"prompt\": \"$prompt\", \"stream\": false}" \
                    > /dev/null &
            done
            wait
        done

        local end=$(date +%s.%N)
        local duration=$(echo "$end - $start" | bc)
        local throughput=$(echo "scale=2; $requests_per_test / $duration" | bc)

        # Track best
        local is_best=""
        if (( $(echo "$throughput > $best_throughput" | bc -l) )); then
            best_throughput=$throughput
            best_parallel=$parallel
            is_best=" ${GREEN}← best${NC}"
        fi

        printf "  parallel=%2d → %5.1fs → ${CYAN}%4.2f req/s${NC}%b\n" "$parallel" "$duration" "$throughput" "$is_best"
    done

    echo ""
    echo -e "${BLUE}=== Recommendation ===${NC}"
    echo ""
    echo -e "  Peak throughput: ${GREEN}${best_throughput} req/s${NC} at parallel=${CYAN}${best_parallel}${NC}"
    echo ""

    # Suggest settings
    if [[ $best_parallel -le 4 ]]; then
        echo -e "  Suggested tier: ${CYAN}minimal${NC} (parallel=4)"
    elif [[ $best_parallel -le 6 ]]; then
        echo -e "  Suggested tier: ${CYAN}light${NC} (parallel=6)"
    elif [[ $best_parallel -le 12 ]]; then
        echo -e "  Suggested tier: ${CYAN}balanced${NC} (parallel=12)"
    else
        echo -e "  Suggested tier: ${CYAN}turbo${NC} (parallel=16)"
    fi
    echo ""
    echo "  Higher parallelism than ${best_parallel} may increase latency without improving throughput."
    echo "  Set OLLAMA_NUM_PARALLEL=${best_parallel} or use the suggested tier."
}

# Main
case "${1:-help}" in
    start)
        shift
        start_ollama "$@"
        ;;
    stop)
        stop_ollama
        ;;
    status)
        show_status
        ;;
    inspect)
        inspect_memory
        ;;
    benchmark)
        run_benchmark
        ;;
    tiers)
        show_tiers
        ;;
    help|--help|-h)
        show_help
        ;;
    *)
        echo -e "${RED}Unknown command: $1${NC}"
        echo ""
        show_help
        exit 1
        ;;
esac
