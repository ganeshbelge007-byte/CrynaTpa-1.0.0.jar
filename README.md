# CrynaTpa  (Paper 26.3)

## Build
Needs JDK 25 and Gradle:

    gradle build

Jar milega: build/libs/CrynaTpa-1.0.0.jar

## Setup
1. Jar ko server ke `plugins/` folder mein daalo
2. Server restart karo
3. `plugins/CrynaTpa/config.yml` edit karo, phir `/crynatpa reload`

## Commands
/tpa <player>       - unke paas teleport request
/tpahere <player>   - unhe apne paas bulao
/tpaccept [player]  - request accept (alias /tpyes)
/tpdeny [player]    - request deny (alias /tpno)
/tpcancel           - apni request cancel
/tptoggle           - requests on/off
/crynatpa reload    - config reload

## Permissions
crynatpa.use (default: everyone)
crynatpa.admin, crynatpa.bypass.cooldown, crynatpa.bypass.delay (default: op)
