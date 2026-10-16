#include <cstdlib>

#include "libshaderc_util/spirv_tools_wrapper.h"

namespace shaderc_util {

bool SpirvToolsAssemble(Compiler::TargetEnv, Compiler::TargetEnvVersion, const string_piece, spv_binary*,
                        std::string* errors) {
  *errors = "SPIR-V assembly is not supported by this build";
  return false;
}

bool SpirvToolsDisassemble(Compiler::TargetEnv, Compiler::TargetEnvVersion, const std::vector<uint32_t>&,
                           std::string* text_or_error) {
  *text_or_error = "SPIR-V disassembly is not supported by this build";
  return false;
}

bool SpirvToolsOptimize(Compiler::TargetEnv, Compiler::TargetEnvVersion, const std::vector<PassId>&,
                        spvtools::OptimizerOptions&, std::vector<uint32_t>*, std::string*) {
  return true;
}

}  // namespace shaderc_util

extern "C" void spvBinaryDestroy(spv_binary binary) {
  if (binary) {
    std::free(binary->code);
    std::free(binary);
  }
}

extern "C" spv_optimizer_options spvOptimizerOptionsCreate() {
  return nullptr;
}

extern "C" void spvOptimizerOptionsDestroy(spv_optimizer_options) {
}

extern "C" void spvOptimizerOptionsSetPreserveBindings(spv_optimizer_options, bool) {
}
