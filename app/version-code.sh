# Sourced by build.sh. version_code NAME [BUILD] prints the Android versionCode for a versionName MAJOR.MINOR.PATCH:
# MAJOR*1000000 + MINOR*10000 + PATCH*100 + BUILD. It does not depend on git history, so a fresh export builds the same number.
# MINOR, PATCH and BUILD must be 0-99, and the result must be above 1100 (the old commit-count builds on the car).
# build_count FILE prints the file's build=N, the count of builds of one version; 0 when there is no such line.
build_count() {
    local line n=0
    if line="$(grep -m1 '^build=' "$1")"; then
        n="${line#build=}"
        n="${n%$'\r'}"
        if [[ ! "$n" =~ ^[0-9]{1,2}$ ]]; then echo "version.properties: build=$n must be a number from 0 to 99" >&2; return 1; fi
    fi
    echo "$(( 10#$n ))"
}
version_code() {
    local re='^([0-9]+)\.([0-9]{1,2})\.([0-9]{1,2})$'
    if [[ ! "$1" =~ $re ]]; then echo "versionName $1 must be MAJOR.MINOR.PATCH with MINOR and PATCH from 0 to 99" >&2; return 1; fi
    local code=$(( 10#${BASH_REMATCH[1]} * 1000000 + 10#${BASH_REMATCH[2]} * 10000 + 10#${BASH_REMATCH[3]} * 100 + 10#${2:-0} ))
    if [ "$code" -le 1100 ]; then echo "versionName $1 gives build number $code; it must be above 1100 (older builds on the car)" >&2; return 1; fi
    echo "$code"
}
