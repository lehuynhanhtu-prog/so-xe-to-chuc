using System;
using System.Diagnostics;
using System.IO;
using System.Windows.Forms;

// Sổ Xe Tổ Chức cho Windows: mở ứng dụng web trong cửa sổ riêng của Microsoft Edge
// (giống một phần mềm, không có thanh địa chỉ). Không có Edge thì mở bằng trình duyệt mặc định.
internal static class SoXeLauncher
{
    private const string AppUrl = "https://lehuynhanhtu-prog.github.io/so-xe-to-chuc/app/";

    [STAThread]
    private static void Main()
    {
        try
        {
            string edge = FindEdge();
            if (edge != null)
            {
                string profile = Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData), "SoXeToChuc", "Edge");
                Directory.CreateDirectory(profile);
                Process.Start(new ProcessStartInfo(edge,
                    "--app=" + AppUrl + " --user-data-dir=\"" + profile + "\" --no-first-run --window-size=1280,860")
                    { UseShellExecute = false });
                return;
            }
            Process.Start(new ProcessStartInfo(AppUrl) { UseShellExecute = true });
        }
        catch (Exception error)
        {
            MessageBox.Show("Không mở được ứng dụng. Hãy mở địa chỉ sau bằng trình duyệt:\r\n" + AppUrl + "\r\n\r\n" + error.Message,
                "Sổ Xe Tổ Chức", MessageBoxButtons.OK, MessageBoxIcon.Information);
        }
    }

    private static string FindEdge()
    {
        string[] bases = {
            Environment.GetEnvironmentVariable("ProgramFiles(x86)"),
            Environment.GetEnvironmentVariable("ProgramFiles"),
            Environment.GetEnvironmentVariable("LOCALAPPDATA")
        };
        foreach (string b in bases)
        {
            if (string.IsNullOrEmpty(b)) continue;
            string candidate = Path.Combine(b, "Microsoft", "Edge", "Application", "msedge.exe");
            if (File.Exists(candidate)) return candidate;
        }
        return null;
    }
}
