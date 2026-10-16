import concurrent.futures
import glob
import os
import shutil
import subprocess
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
WORK = os.path.join(HERE, '..', '..', 'build', 'shaderc')
SHADERC = os.path.join(WORK, 'shaderc')
GLSLANG = os.path.join(SHADERC, 'third_party', 'glslang')

REPOSITORIES = {
    '': ('google/shaderc', 'd792558a8902cb39b1c237243cc4edab226513a5'),
    'third_party/glslang': ('KhronosGroup/glslang', 'd73712b8f6c9047b09e99614e20d456d5ada2390'),
    'third_party/spirv-headers': ('KhronosGroup/SPIRV-Headers', '8b246ff75c6615ba4532fe4fde20f1be090c3764'),
    'third_party/spirv-tools': ('KhronosGroup/SPIRV-Tools', '04896c462d9f3f504c99a4698605b6524af813c1'),
}

TARGETS = {
    'linux/x64': ('x86_64-linux-gnu.2.17', 'libshaderc.so'),
    'linux/arm64': ('aarch64-linux-gnu.2.17', 'libshaderc.so'),
    'windows/x64': ('x86_64-windows-gnu', 'shaderc.dll'),
    'windows/arm64': ('aarch64-windows-gnu', 'shaderc.dll'),
}


def fetch():
    if os.path.isdir(os.path.join(SHADERC, '.git')):
        return
    for path, (repository, commit) in REPOSITORIES.items():
        directory = os.path.join(SHADERC, path)
        os.makedirs(directory, exist_ok=True)
        git = ['git', '-C', directory]
        subprocess.run([*git, 'init', '-q'], check=True)
        subprocess.run([*git, 'fetch', '-q', '--depth', '1', f'https://github.com/{repository}.git', commit],
                       check=True)
        subprocess.run([*git, 'checkout', '-q', 'FETCH_HEAD'], check=True)
    subprocess.run(['git', '-C', SHADERC, 'apply', os.path.join(HERE, 'compiler.patch')], check=True)
    os.makedirs(os.path.join(WORK, 'include', 'glslang'), exist_ok=True)
    subprocess.run([sys.executable, 'build_info.py', '.', '-i', 'build_info.h.tmpl',
                    '-o', os.path.join(WORK, 'include', 'glslang', 'build_info.h')], cwd=GLSLANG, check=True)


def sources(windows):
    files = glob.glob(f'{GLSLANG}/glslang/MachineIndependent/*.cpp')
    files += glob.glob(f'{GLSLANG}/glslang/MachineIndependent/preprocessor/*.cpp')
    files += glob.glob(f'{GLSLANG}/glslang/GenericCodeGen/*.cpp')
    files.append(f'{GLSLANG}/glslang/OSDependent/{"Windows" if windows else "Unix"}/ossource.cpp')
    files += [f'{GLSLANG}/SPIRV/{name}.cpp'
              for name in ('GlslangToSpv', 'InReadableOrder', 'Logger', 'SpvBuilder', 'SpvPostProcess', 'doc')]
    files += [f'{SHADERC}/libshaderc_util/src/{name}.cc'
              for name in ('compiler', 'file_finder', 'io_shaderc', 'message', 'resources', 'shader_stage',
                           'version_profile')]
    files += [f'{SHADERC}/libshaderc/src/shaderc.cc', os.path.join(HERE, 'spirv_tools_stub.cc')]
    return files


def build(platform):
    triple, library = TARGETS[platform]
    windows = platform.startswith('windows')
    objects = os.path.join(WORK, 'obj', platform)
    os.makedirs(objects, exist_ok=True)
    optimize = ['-Oz'] if windows else ['-Oz', '-flto']
    flags = ['-target', triple, '-std=c++17', *optimize, '-DNDEBUG', '-w', '-ffunction-sections', '-fdata-sections',
             '-fvisibility=hidden', '-fvisibility-inlines-hidden', '-DSHADERC_SHAREDLIB', '-DSHADERC_IMPLEMENTATION',
             '-DENABLE_OPT=0', f'-I{WORK}/include', f'-I{GLSLANG}', f'-I{SHADERC}/libshaderc/include',
             f'-I{SHADERC}/libshaderc_util/include', f'-I{SHADERC}/third_party/spirv-tools/include',
             f'-I{SHADERC}/third_party/spirv-headers/include']
    flags += ['-DGLSLANG_OSINCLUDE_WIN32'] if windows else ['-DGLSLANG_OSINCLUDE_UNIX', '-fPIC']

    def compile_source(source):
        target = os.path.join(objects, os.path.basename(source) + '.o')
        subprocess.run(['zig', 'c++', *flags, '-c', source, '-o', target], check=True)
        return target

    with concurrent.futures.ThreadPoolExecutor(os.cpu_count()) as pool:
        compiled = list(pool.map(compile_source, sources(windows)))
    output = os.path.join(HERE, platform, 'org', 'lwjgl', 'shaderc', library)
    os.makedirs(os.path.dirname(output), exist_ok=True)
    link = ['zig', 'c++', '-target', triple, '-shared', '-s', *optimize, '-Wl,--gc-sections', '-o', output, *compiled]
    if not windows:
        link += ['-Wl,-soname,libshaderc.so', f'-Wl,--version-script={HERE}/exports.map']
    subprocess.run(link, check=True)
    for leftover in glob.glob(os.path.join(os.path.dirname(output), '*.lib')) + glob.glob(output[:-4] + '.pdb'):
        os.remove(leftover)
    print(platform, os.path.getsize(output))


if __name__ == '__main__':
    if shutil.which('zig') is None:
        sys.exit('zig is required to cross-compile shaderc')
    fetch()
    for platform in sys.argv[1:] or TARGETS:
        build(platform)
