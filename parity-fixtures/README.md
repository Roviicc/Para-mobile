# The parity cases

Questions about Para's route rules, each with the answer the website's own code gives. The core in `shared/` has to give the same ones. The tests are in `shared/src/commonTest/kotlin/ph/para/shared/parity/`. They ask the core every case, and say how many each rule has, so new cases fail until they are asked too.

**Never edit these files.** They are copied from [ParaOrg/Para's `tests/parity-cases/`](https://github.com/ParaOrg/Para/tree/0ff24fd7bb936d77ce7407536b602a4a0fd6b0d5/tests/parity-cases), commit `0ff24fd7bb936d77ce7407536b602a4a0fd6b0d5` (31 December 2026). Para's [`scripts/parity/README.md`](https://github.com/ParaOrg/Para/blob/0ff24fd7bb936d77ce7407536b602a4a0fd6b0d5/scripts/parity/README.md) says what each file holds and how answers are compared.

When a case fails, the Kotlin is wrong, not the case. If the website itself looks wrong, say so in Para's repository. The case changes there first, and is copied here after.

## Refresh them

```sh
git clone --depth 1 https://github.com/ParaOrg/Para /tmp/para
cp /tmp/para/tests/parity-cases/*.json parity-fixtures/
git -C /tmp/para rev-parse HEAD   # write this commit above, in the links too
./gradlew :shared:jvmTest :shared:testAndroidHostTest
```

Read the diff before you change any Kotlin. One case is one line, so it shows which answers moved.

## Licence

`map-kept.json` is a copy of Para's published map: © Para contributors, under the [ODbL](https://opendatacommons.org/licenses/odbl/1-0/), as its `attribution` says. It is not under this repository's MIT licence.
