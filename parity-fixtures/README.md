# The parity cases

Questions about Para's route rules, each with the answer the website's own code gives. The core in `shared/` has to give the same ones. The tests are in `shared/src/commonTest/kotlin/ph/para/shared/parity/`. They ask the core every case, and say how many each rule has, so new cases fail until they are asked too.

**Never edit these files.** They are copied from [ParaOrg/Para's `tests/parity-cases/`](https://github.com/ParaOrg/Para/tree/b1dc946b596d5bb0ff37df63e52172ca312c7d1a/tests/parity-cases), commit `b1dc946b596d5bb0ff37df63e52172ca312c7d1a` (1 January 2027). Para's [`scripts/parity/README.md`](https://github.com/ParaOrg/Para/blob/b1dc946b596d5bb0ff37df63e52172ca312c7d1a/scripts/parity/README.md) says what each file holds and how answers are compared.

When a case fails, the Kotlin is wrong, not the case. If the website itself looks wrong, say so in Para's repository. The case changes there first, and is copied here after.

## Refresh them

```sh
git clone --depth 1 https://github.com/ParaOrg/Para /tmp/para
cp /tmp/para/tests/parity-cases/*.json parity-fixtures/
cp parity-fixtures/fare-file-published.json androidApp/src/main/assets/published/fares.v1.json
git -C /tmp/para rev-parse HEAD   # write this commit above, in the links too
./gradlew :shared:jvmTest :shared:testAndroidHostTest :androidApp:testDebugUnitTest
```

The third line is the fares file the app ships with, for a phone that has not reached the network yet. A test holds the two copies equal.

Read the diff before you change any Kotlin. One case is one line, so it shows which answers moved.

## Licence

`map-kept.json` is a copy of Para's published map: © Para contributors, under the [ODbL](https://opendatacommons.org/licenses/odbl/1-0/), as its `attribution` says. It is not under this repository's MIT licence.
