// Runs a program on a Windows desktop of its own, which nobody sees. tools/hidden-desktop.js compiles this through Windows
// PowerShell, whose compiler knows C# 5 only, and says what each part is for.
//
// Everything the program starts lands on the same desktop, and all of it ends with this process: it is one job of Windows.
// None of it can hold or move the mouse, or touch the clipboard. Windows has one of each for all desktops, and a hold on the
// mouse outlives the program that made it. Both belong to the "window station", so the programs get theirs without the rights
// that such calls ask for, and Windows itself says no.
using System;
using System.Collections.Generic;
using System.ComponentModel;
using System.Diagnostics;
using System.Linq;
using System.Runtime.InteropServices;
using System.Text;
using System.Threading;

public static class HiddenDesktop
{
    public const string Prefix = "Faetouched-";          // and the pid of the starter
    public const int Shown = 8;                          // the exit code when a window came up where somebody could see it
    const uint StationRights = 0x000F037F & ~0x0014u;    // all of them but WINSTA_WRITEATTRIBUTES (the mouse) and WINSTA_ACCESSCLIPBOARD
    const uint DesktopRights = 0x000F01FF, LookOnly = 0x0041;
    const int LookEveryMs = 200;

    [StructLayout(LayoutKind.Sequential, CharSet = CharSet.Unicode)]
    struct Startup { public int cb; public string reserved, desktop, title; public int x, y, w, h, cw, ch, fill, flags; public short show, more; public IntPtr more2, input, output, error; }
    [StructLayout(LayoutKind.Sequential)] struct Started { public IntPtr process, thread; public int pid, tid; }
    [StructLayout(LayoutKind.Sequential)] struct Inheritable { public int size; public IntPtr descriptor; public int inherit; }
    [StructLayout(LayoutKind.Sequential)] struct Box { public int L, T, R, B; }
    [StructLayout(LayoutKind.Sequential)]
    struct Limits
    {
        public long processTime, jobTime; public uint flags; public UIntPtr least, most; public uint processes; public UIntPtr affinity; public uint priority, scheduling;
        public ulong a, b, c, d, e, f; public UIntPtr processMemory, jobMemory, peakProcess, peakJob;
    }
    delegate bool Each(IntPtr window, IntPtr extra);
    delegate bool EachName([MarshalAs(UnmanagedType.LPWStr)] string name, IntPtr extra);

    [DllImport("user32", CharSet = CharSet.Unicode, SetLastError = true)] static extern IntPtr OpenWindowStation(string name, bool inherit, uint access);
    [DllImport("user32", SetLastError = true)] static extern bool SetProcessWindowStation(IntPtr station);
    [DllImport("user32")] static extern IntPtr GetProcessWindowStation();
    [DllImport("user32", CharSet = CharSet.Unicode, SetLastError = true)] static extern IntPtr CreateDesktop(string name, IntPtr device, IntPtr mode, int flags, uint access, IntPtr security);
    [DllImport("user32", CharSet = CharSet.Unicode, SetLastError = true)] static extern IntPtr OpenDesktop(string name, int flags, bool inherit, uint access);
    [DllImport("user32")] static extern bool CloseDesktop(IntPtr desktop);
    [DllImport("user32", SetLastError = true)] static extern bool SetThreadDesktop(IntPtr desktop);
    [DllImport("user32", CharSet = CharSet.Unicode)] static extern bool EnumDesktops(IntPtr station, EachName each, IntPtr extra);
    [DllImport("user32")] static extern bool EnumDesktopWindows(IntPtr desktop, Each each, IntPtr extra);
    [DllImport("user32")] static extern bool IsWindowVisible(IntPtr window);
    [DllImport("user32")] static extern int GetWindowThreadProcessId(IntPtr window, out int pid);
    [DllImport("user32", CharSet = CharSet.Unicode)] static extern int GetWindowText(IntPtr window, StringBuilder text, int most);
    [DllImport("user32", CharSet = CharSet.Unicode)] static extern int GetClassName(IntPtr window, StringBuilder text, int most);
    [DllImport("user32", SetLastError = true)] static extern bool PostMessage(IntPtr window, uint message, IntPtr w, IntPtr l);
    [DllImport("user32")] static extern bool GetClipCursor(out Box held);
    [DllImport("user32")] static extern int GetSystemMetrics(int what);
    [DllImport("kernel32", CharSet = CharSet.Unicode, SetLastError = true)]
    static extern bool CreateProcess(string program, StringBuilder line, IntPtr a, IntPtr b, bool inherit, int flags, IntPtr environment, string folder, ref Startup startup, out Started started);
    [DllImport("kernel32")] static extern uint ResumeThread(IntPtr thread);
    [DllImport("kernel32")] static extern bool TerminateProcess(IntPtr process, uint code);
    [DllImport("kernel32")] static extern bool GetExitCodeProcess(IntPtr process, out uint code);
    [DllImport("kernel32")] static extern bool CloseHandle(IntPtr handle);
    [DllImport("kernel32")] static extern IntPtr GetStdHandle(int which);
    [DllImport("kernel32", SetLastError = true)] static extern IntPtr OpenProcess(uint access, bool inherit, int pid);
    [DllImport("kernel32")] static extern uint WaitForMultipleObjects(int count, IntPtr[] handles, bool all, uint ms);
    [DllImport("kernel32", CharSet = CharSet.Unicode, SetLastError = true)] static extern IntPtr CreateJobObject(IntPtr security, string name);
    [DllImport("kernel32", SetLastError = true)] static extern bool SetInformationJobObject(IntPtr job, int what, ref Limits limits, int size);
    [DllImport("kernel32", SetLastError = true)] static extern bool QueryInformationJobObject(IntPtr job, int what, IntPtr to, int size, IntPtr used);
    [DllImport("kernel32", SetLastError = true)] static extern bool AssignProcessToJobObject(IntPtr job, IntPtr process);

    static IntPtr Good(IntPtr handle, string what) { if (handle == IntPtr.Zero) throw new Win32Exception(Marshal.GetLastWin32Error(), what + ": " + new Win32Exception(Marshal.GetLastWin32Error()).Message); return handle; }
    static void Good(bool worked, string what) { if (!worked) Good(IntPtr.Zero, what); }

    /// <summary>Runs the command line and returns its exit code. It ends, with all that it started, when the process `parent` is gone.</summary>
    public static int Run(string line, int parent)
    {
        IntPtr asked = Good(OpenProcess(0x00100000, false, parent), "the script that asked is gone");
        Good(SetProcessWindowStation(Good(OpenWindowStation("WinSta0", true, StationRights), "open the window station")), "use the window station");
        string name = Prefix + Process.GetCurrentProcess().Id;
        // Held until the end: Windows takes a desktop away that nobody holds, and a program that has no window yet with it.
        IntPtr desktop = Good(CreateDesktop(name, IntPtr.Zero, IntPtr.Zero, 0, DesktopRights, IntPtr.Zero), "make a desktop");
        IntPtr job = Good(CreateJobObject(IntPtr.Zero, null), "make a job");
        Limits limits = new Limits(); limits.flags = 0x2000; // all of it ends when the job's last handle is closed, which is ours
        Good(SetInformationJobObject(job, 9, ref limits, Marshal.SizeOf(limits)), "limit the job");

        Environment.SetEnvironmentVariable("FAETOUCHED_DESKTOP", name); // so that a script knows where it is
        Startup startup = new Startup(); startup.cb = Marshal.SizeOf(startup);
        // The name alone. With the station's name before it, Windows opens the station anew, with every right.
        startup.desktop = name;
        startup.flags = 0x100; // the output goes where ours does
        startup.input = GetStdHandle(-10); startup.output = GetStdHandle(-11); startup.error = GetStdHandle(-12);
        Started started;
        // begun standing still, so that nothing of it runs outside the job; and with no console window of its own
        Good(CreateProcess(null, new StringBuilder(line), IntPtr.Zero, IntPtr.Zero, true, 0x08000004, IntPtr.Zero, null, ref startup, out started), "start " + line);
        if (!AssignProcessToJobObject(job, started.process)) { TerminateProcess(started.process, 1); Good(false, "put it into the job"); }
        ResumeThread(started.thread); CloseHandle(started.thread);

        IntPtr seen = Good(OpenDesktop("Default", 0, false, LookOnly), "look at the visible desktop");
        IntPtr[] both = { started.process, asked };
        long looks = 0, held = 0; string shown = null; uint code = 1, woke;
        while ((woke = WaitForMultipleObjects(2, both, false, LookEveryMs)) == 0x102 && shown == null)
        {
            looks++;
            if (Held()) held++;
            HashSet<int> mine = Inside(job);
            foreach (IntPtr w in Windows(seen)) { int pid; GetWindowThreadProcessId(w, out pid); if (mine.Contains(pid) && IsWindowVisible(w)) shown = Text(w); }
        }
        if (woke == 0) GetExitCodeProcess(started.process, out code);
        CloseHandle(job);
        // Whose hold it was can't be told: a game of the author's holds the mouse too. Ours can't.
        Console.Error.WriteLine("hidden desktop: " + looks + " looks, " + (shown == null ? "no window of ours could be seen" : "ENDED, since a window of ours could be seen: " + shown)
            + "; the mouse was held in " + held + " of them" + (woke == 1 ? "; ENDED, since the script that asked is gone" : ""));
        CloseDesktop(seen); CloseDesktop(desktop);
        return shown != null ? Shown : unchecked((int)code);
    }

    /// <summary>One line for each hidden desktop: its name, and each window on it as "pid class title".</summary>
    public static string[] List()
    {
        List<string> all = new List<string>();
        foreach (string name in Names())
        {
            IntPtr d = OpenDesktop(name, 0, false, LookOnly);
            if (d == IntPtr.Zero) continue; // it has just gone
            all.Add(name + "\t" + string.Join("\t", Windows(d).Where(IsWindowVisible).Select(w => { int pid; GetWindowThreadProcessId(w, out pid); return pid + " " + Class(w) + " " + Text(w); }).ToArray()));
            CloseDesktop(d);
        }
        return all.ToArray();
    }

    /// <summary>Sends every game window there what a click on its cross sends, so that Minecraft saves and ends. Returns to how many.</summary>
    public static int Close(string name)
    {
        if (!name.StartsWith(Prefix)) throw new ArgumentException("not a desktop of ours: " + name);
        int asked = 0; Exception wrong = null;
        // messages don't go from one desktop to another, so it takes a thread that belongs there
        Thread t = new Thread(() =>
        {
            try
            {
                IntPtr d = Good(OpenDesktop(name, 0, false, DesktopRights), "reach " + name);
                Good(SetThreadDesktop(d), "go to " + name);
                foreach (IntPtr w in Windows(d)) if (Class(w) == "GLFW30" && Text(w).Length > 0 && PostMessage(w, 0x10, IntPtr.Zero, IntPtr.Zero)) asked++;
            }
            catch (Exception e) { wrong = e; }
        });
        t.Start(); t.Join();
        if (wrong != null) throw wrong;
        return asked;
    }

    static List<string> Names()
    {
        List<string> names = new List<string>();
        EnumDesktops(GetProcessWindowStation(), (n, _) => { if (n.StartsWith(Prefix)) names.Add(n); return true; }, IntPtr.Zero);
        return names;
    }

    static List<IntPtr> Windows(IntPtr desktop) { List<IntPtr> all = new List<IntPtr>(); EnumDesktopWindows(desktop, (w, _) => { all.Add(w); return true; }, IntPtr.Zero); return all; }
    static string Text(IntPtr window) { StringBuilder t = new StringBuilder(300); GetWindowText(window, t, 300); return t.ToString(); }
    static string Class(IntPtr window) { StringBuilder t = new StringBuilder(100); GetClassName(window, t, 100); return t.ToString(); }

    /// <summary>Whether the mouse may not go everywhere. Two pixels are allowed: the range moves by one on its own.</summary>
    static bool Held()
    {
        Box now; if (!GetClipCursor(out now)) return false;
        int left = GetSystemMetrics(76), top = GetSystemMetrics(77);
        return now.L > left + 2 || now.T > top + 2 || now.R < left + GetSystemMetrics(78) - 2 || now.B < top + GetSystemMetrics(79) - 2;
    }

    static HashSet<int> Inside(IntPtr job)
    {
        const int most = 1000;
        HashSet<int> pids = new HashSet<int>();
        IntPtr to = Marshal.AllocHGlobal(8 + most * IntPtr.Size);
        if (QueryInformationJobObject(job, 3, to, 8 + most * IntPtr.Size, IntPtr.Zero))
            for (int i = 0, n = Marshal.ReadInt32(to, 4); i < n; i++) pids.Add((int)Marshal.ReadIntPtr(to, 8 + i * IntPtr.Size));
        Marshal.FreeHGlobal(to);
        return pids;
    }
}
