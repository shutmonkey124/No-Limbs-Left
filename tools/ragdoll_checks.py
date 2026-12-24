"""Checks the ragdolls without the game: they must not need it (only fr.nolimbsleft.ragdoll.level may).

Compiles them with nothing but JOML and runs, of tools/ragdoll: RagdollChecks (whole bodies, the engine), LeggedChecks (trunks on
legs), GolemChecks (an iron golem), HalfChecks (the
halves of a split body), LimbChecks (torn-off limbs and heads) and BlowChecks (blows struck on them). Needs a JDK 17 or later and JOML in Gradle's
cache (any build puts it there).

    python tools/ragdoll_checks.py                        all of them
    python tools/ragdoll_checks.py bodies [scene]         one of them: bodies (only the scenes named so), legged, golem, halves, limbs or blows
"""
import os
import pathlib
import subprocess
import sys
import tempfile

ROOT = pathlib.Path(__file__).resolve().parent.parent
MOD = ROOT / "src/main/java/fr/nolimbsleft"
GRADLE = pathlib.Path(os.environ.get("GRADLE_USER_HOME", pathlib.Path.home() / ".gradle"))
LIMB = ("BodyPlan", "GolemBody", "Limb", "LimbBuild", "LimbPrediction", "LimbRagdoll", "LimbState", "LimbTuning", "SpiderBody")
CORPSE = ("CorpseRagdoll", "CorpseTuning", "BodyMeasures", "LeggedBuild", "LeggedMeasures", "LeggedRagdoll")
CHECKS = {"bodies": "RagdollChecks", "legged": "fr.nolimbsleft.client.corpse.LeggedChecks", "golem": "fr.nolimbsleft.client.corpse.GolemChecks", "halves": "fr.nolimbsleft.client.gore.HalfChecks", "limbs": "LimbChecks", "blows": "BlowChecks"}


def main():
    jars = [jar for jar in GRADLE.glob("caches/modules-2/files-2.1/org.joml/joml/*/*/joml-*.jar") if "sources" not in jar.name]
    if not jars:
        sys.exit("JOML is not in Gradle's cache: build the mod once")
    wanted = sys.argv[1:2] or list(CHECKS)
    if wanted[0] not in CHECKS:
        sys.exit(__doc__)
    home = os.environ.get("JAVA_HOME")
    tool = lambda name: str(pathlib.Path(home, "bin", name)) if home else name
    sources = [*(MOD / "ragdoll").glob("*.java"), *(MOD / f"client/gore/{name}.java" for name in ("HalfRagdoll", "HalfTuning")),
               *(MOD / f"client/corpse/{name}.java" for name in CORPSE), *(MOD / f"limb/{name}.java" for name in LIMB), *(ROOT / "tools/ragdoll").glob("*Checks.java")]
    with tempfile.TemporaryDirectory() as out:
        compiled = subprocess.run([tool("javac"), "-encoding", "UTF-8", "--release", "17", "-Xlint:all", "-cp", str(jars[0]), "-d", out, *map(str, sources)])
        if compiled.returncode:
            sys.exit(compiled.returncode)
        java = [tool("java"), "-cp", os.pathsep.join([str(jars[0]), out])]
        sys.exit(max(subprocess.run([*java, CHECKS[name], *sys.argv[2:]]).returncode for name in wanted))


main()
