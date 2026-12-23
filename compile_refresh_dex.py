import os
import shutil
import subprocess

base_dir = os.path.dirname(os.path.abspath(__file__))
build_dir = os.path.join(base_dir, 'refresh_build')
classes_dir = os.path.join(build_dir, 'classes')
dex_dir = os.path.join(build_dir, 'dex')
for directory in (classes_dir, dex_dir):
    if os.path.isdir(directory):
        shutil.rmtree(directory)
    os.makedirs(directory)


def find_tool(name):
    tool = shutil.which(name)
    if tool:
        return tool
    java_home = os.environ.get('JAVA_HOME', '')
    if java_home:
        candidate = os.path.join(java_home, 'bin', f'{name}.exe' if os.name == 'nt' else name)
        if os.path.exists(candidate):
            return candidate
    return name


javac = find_tool('javac')
java = find_tool('java')
r8 = os.path.join(base_dir, 'build-tools', 'r8.jar')
android_jar = os.path.join(base_dir, 'build-tools', 'android.jar')
source = os.path.join(base_dir, 'refresh_helper_source', 'RefreshRoot.java')

print('1. Compiling SurfaceFlinger refresh helper...')
result = subprocess.run(
    [javac, '-encoding', 'UTF-8', '-source', '8', '-target', '8',
     '-classpath', android_jar, '-d', classes_dir, source],
    capture_output=True, text=True)
print('javac:', result.returncode, result.stdout, result.stderr)
if result.returncode != 0:
    raise SystemExit(1)

class_files = []
for root, _, files in os.walk(classes_dir):
    for name in files:
        if name.endswith('.class'):
            class_files.append(os.path.join(root, name))

print('2. Converting helper to DEX...')
result = subprocess.run(
    [java, '-cp', r8, 'com.android.tools.r8.D8', '--release', '--min-api', '26',
     '--lib', android_jar, '--output', dex_dir] + class_files,
    capture_output=True, text=True)
print('D8:', result.returncode, result.stdout, result.stderr)
if result.returncode != 0:
    raise SystemExit(1)

target = os.path.join(base_dir, 'ResolutionMasterApp', 'assets', 'refresh-root.dex')
shutil.copyfile(os.path.join(dex_dir, 'classes.dex'), target)
print(f'SUCCESS! Built {target} ({os.path.getsize(target)} bytes)')
