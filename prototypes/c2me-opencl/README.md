# C2ME's OpenCL add-on beside Lithostitched (B-231)

Checks for Faetouched Fixes' `c2me_opencl_lithostitched` (`fixes/src/main/java/net/faetouched/fixes/fix/c2me/`),
which gives C2ME's OpenCL add-on (0.4.0-alpha.0.124) translators for the terrain nodes it lacks in this pack:
Lithostitched's shift (a reposition node in C2ME's compiler) and its cellular function.

## The card check

    node tools/fixes.js build
    node prototypes/c2me-opencl/run-card-check.js RTX            (build options: -cl-std=CL1.2 only)
    node prototypes/c2me-opencl/run-card-check.js RTX addon      (the add-on's own build options)

`CellularCardCheck.java` runs the fix's OpenCL cellular helpers (`CellularOpenCl.HELPERS`) on the graphics card
through LWJGL's OpenCL binding (taken out of the add-on's jar; LWJGL is BSD-licensed) and compares each answer
bit for bit with `CellularTwin`, the same arithmetic in Java, which `CellularOpenClTest` holds against
Lithostitched's own sampling. 40 rounds of random seeds (the benchmark's seed and the pack's salt in the first),
grid sizes, jitters and salts, every return type, 65,536 positions each, half 2D and half 3D. Never run it while
the game is open: the card is the game's.

Results on the author's NVIDIA GeForce RTX 3060 (OpenCL 3.0 CUDA), 2026-12-17:

- with the add-on's options as its log shows them on this card (`-cl-std=CL1.2 -cl-fp32-correctly-rounded-divide-sqrt
  -cl-kernel-arg-info -cl-nv-opt-level=1 -nv-use-200772613`; its `-D` defines name its own kernels and are left out):
  18,350,080 samples, 0 different (the same with `-cl-std=CL3.0` and the first three);
- with `-cl-std=CL1.2` only: 757,088 different, all of the `distance_2_div` return type and one unit in the last
  place: the card's compiler turns the double division and rounding back into a float division, which OpenCL
  rounds correctly only with that option. The add-on passes it on every build, and the pack uses `cell_value`.

## In the game's terrain

`prototypes/unium-bench/run.js` has the setups (`b231-*`): see its header and `knowledge/archive/fixes-v1/faetouched_fixes.md`,
`c2me_opencl_lithostitched`, for what they measured.
