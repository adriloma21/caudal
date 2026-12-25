// Solo para el PC. jpackage cierra el .msi con light.exe (WiX), que lo valida con el servicio de instalación de
// Windows, y la cuenta del runner («Servicio de red») no puede usarlo: fallaba con el código 216. Este sustituto
// llama al light.exe de verdad sin validar (-sval). El .msi que sale es el mismo.
// Se compila con el csc.exe que trae Windows, que solo entiende C# 5.
using System;
using System.Diagnostics;
using System.IO;

class Light
{
    static int Main()
    {
        // los argumentos tal cual llegaron, quitando el nombre del programa (con o sin comillas)
        string linea = Environment.CommandLine;
        int fin = linea.StartsWith("\"") ? linea.IndexOf('"', 1) : linea.IndexOf(' ') - 1;
        string resto = fin >= 0 ? linea.Substring(fin + 1) : "";

        string aqui = Path.GetDirectoryName(typeof(Light).Assembly.Location);
        ProcessStartInfo info = new ProcessStartInfo(Path.Combine(aqui, "light-real.exe"), "-sval " + resto);
        info.UseShellExecute = false;
        info.CreateNoWindow = true;
        info.RedirectStandardOutput = true;
        info.RedirectStandardError = true;
        using (Process proceso = Process.Start(info))
        {
            proceso.ErrorDataReceived += delegate(object s, DataReceivedEventArgs e) { if (e.Data != null) Console.Error.WriteLine(e.Data); };
            proceso.BeginErrorReadLine();
            Console.Write(proceso.StandardOutput.ReadToEnd());
            proceso.WaitForExit();
            return proceso.ExitCode;
        }
    }
}
