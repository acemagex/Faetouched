# Milliseconds since somebody last touched mouse or keyboard, by Windows' own count.
Add-Type -TypeDefinition @'
using System;
using System.Runtime.InteropServices;
public static class Idle {
    [StructLayout(LayoutKind.Sequential)] struct Last { public uint size; public uint time; }
    [DllImport("user32.dll")] static extern bool GetLastInputInfo(ref Last l);
    public static long Ms() {
        var l = new Last();
        l.size = (uint) Marshal.SizeOf(l);
        if (!GetLastInputInfo(ref l)) throw new Exception("Windows does not say");
        return unchecked((uint) Environment.TickCount - l.time);
    }
}
'@
[Idle]::Ms()
