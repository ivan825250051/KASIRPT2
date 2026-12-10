$ProgressPreference = 'SilentlyContinue'
$code = @'
using System;
using System.Drawing;
using System.Drawing.Imaging;
using System.IO;
using System.Runtime.InteropServices;
using System.Runtime.InteropServices.ComTypes;
using System.Threading;

public static class RockPizzaCam {
    [ComImport, Guid("29840822-5B84-11D0-BD3B-00A0C911CE86"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
    public interface ICreateDevEnum {
        [PreserveSig] int CreateClassEnumerator([In] ref Guid pType, out IEnumMoniker ppEnumMoniker, [In] int dwFlags);
    }
    [ComImport, Guid("56A86895-0AD4-11CE-B03A-0020AF0BA770"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
    public interface IBaseFilter { }
    [ComImport, Guid("56A868A9-0AD4-11CE-B03A-0020AF0BA770"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
    public interface IGraphBuilder {
        [PreserveSig] int AddFilter([In] IBaseFilter pFilter, [In, MarshalAs(UnmanagedType.LPWStr)] string pName);
    }
    [ComImport, Guid("93E5A4E0-2D50-11D2-ABFA-00A0C9C6E38D"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
    public interface ICaptureGraphBuilder2 {
        [PreserveSig] int SetFiltergraph([In] IGraphBuilder pfg);
        [PreserveSig] int GetFiltergraph(out IGraphBuilder ppfg);
        [PreserveSig] int SetOutputFileName([In] ref Guid pType, [In, MarshalAs(UnmanagedType.LPWStr)] string lpstrFile, out IBaseFilter ppbf, out IntPtr ppSink);
        [PreserveSig] int FindInterface([In] IntPtr pCategory, [In] IntPtr pType, [In] IBaseFilter pbf, [In] ref Guid riid, [MarshalAs(UnmanagedType.IUnknown)] out object ppint);
        [PreserveSig] int RenderStream([In] IntPtr pCategory, [In] IntPtr pType, [In, MarshalAs(UnmanagedType.IUnknown)] object pSource, [In] IBaseFilter pfCompressor, [In] IBaseFilter pfRenderer);
    }
    [ComImport, Guid("6B652FFF-11FE-4FCE-92AD-0266B5D7C78F"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
    public interface ISampleGrabber {
        [PreserveSig] int SetOneShot([In, MarshalAs(UnmanagedType.Bool)] bool OneShot);
        [PreserveSig] int SetMediaType([In, MarshalAs(UnmanagedType.LPStruct)] AMMediaType pmt);
        [PreserveSig] int GetConnectedMediaType([Out, MarshalAs(UnmanagedType.LPStruct)] AMMediaType pmt);
        [PreserveSig] int SetBufferSamples([In, MarshalAs(UnmanagedType.Bool)] bool BufferThem);
        [PreserveSig] int GetCurrentBuffer(ref int pBufferSize, IntPtr pBuffer);
        [PreserveSig] int GetCurrentSample(out IntPtr ppSample);
        [PreserveSig] int SetCallback(IntPtr pCallback, int WhichMethodToCallback);
    }
    [ComImport, Guid("56A868B1-0AD4-11CE-B03A-0020AF0BA770"), InterfaceType(ComInterfaceType.InterfaceIsDual)]
    public interface IMediaControl {
        [PreserveSig] int Run();
        [PreserveSig] int Pause();
        [PreserveSig] int Stop();
    }
    [StructLayout(LayoutKind.Sequential)]
    public class AMMediaType {
        public Guid majorType;
        public Guid subType;
        [MarshalAs(UnmanagedType.Bool)] public bool fixedSizeSamples;
        [MarshalAs(UnmanagedType.Bool)] public bool temporalCompression;
        public int sampleSize;
        public Guid formatType;
        public IntPtr unkPtr;
        public int formatSize;
        public IntPtr formatPtr;
    }
    [StructLayout(LayoutKind.Sequential)] public struct Rect { public int left, top, right, bottom; }
    [StructLayout(LayoutKind.Sequential)]
    public struct BitmapInfoHeader {
        public int size, width, height;
        public short planes, bitCount;
        public int compression, imageSize, xPelsPerMeter, yPelsPerMeter, clrUsed, clrImportant;
    }
    [StructLayout(LayoutKind.Sequential)]
    public struct VideoInfoHeader {
        public Rect srcRect, targetRect;
        public int bitRate, bitErrorRate;
        public long avgTimePerFrame;
        public BitmapInfoHeader bmiHeader;
    }
    public static int Run() {
        IMediaControl mc = null;
        IntPtr bufPtr = IntPtr.Zero;
        try {
            ICreateDevEnum devEnum = (ICreateDevEnum)Activator.CreateInstance(Type.GetTypeFromCLSID(new Guid("62BE5D10-60EB-11D0-BD3B-00A0C911CE86")));
            Guid videoCat = new Guid("860BB310-5D01-11D0-BD3B-00A0C911CE86");
            IEnumMoniker enumMon;
            if (devEnum.CreateClassEnumerator(ref videoCat, out enumMon, 0) != 0 || enumMon == null) return 2;
            IMoniker[] mons = new IMoniker[1];
            if (enumMon.Next(1, mons, IntPtr.Zero) != 0 || mons[0] == null) return 2;
            Guid iidFilter = new Guid("56A86895-0AD4-11CE-B03A-0020AF0BA770");
            object capObj;
            mons[0].BindToObject(null, null, ref iidFilter, out capObj);
            IBaseFilter capFilter = (IBaseFilter)capObj;
            IGraphBuilder graph = (IGraphBuilder)Activator.CreateInstance(Type.GetTypeFromCLSID(new Guid("E436EBB3-524F-11CE-9F53-0020AF0BA770")));
            ICaptureGraphBuilder2 capGraph = (ICaptureGraphBuilder2)Activator.CreateInstance(Type.GetTypeFromCLSID(new Guid("BF87B6E1-8C27-11D0-B3F0-00AA003761C5")));
            capGraph.SetFiltergraph(graph);
            object grabObj = Activator.CreateInstance(Type.GetTypeFromCLSID(new Guid("C1F400A0-3F08-11D3-9F0B-006008039E37")));
            ISampleGrabber grabber = (ISampleGrabber)grabObj;
            IBaseFilter grabFilter = (IBaseFilter)grabObj;
            IBaseFilter nullRenderer = (IBaseFilter)Activator.CreateInstance(Type.GetTypeFromCLSID(new Guid("C1F400A4-3F08-11D3-9F0B-006008039E37")));
            AMMediaType mt = new AMMediaType();
            mt.majorType = new Guid("73646976-0000-0010-8000-00AA00389B71");
            mt.subType = new Guid("E436EB7D-524F-11CE-9F53-0020AF0BA770");
            mt.formatType = Guid.Empty;
            grabber.SetMediaType(mt);
            grabber.SetBufferSamples(true);
            grabber.SetOneShot(false);
            graph.AddFilter(capFilter, "Cam");
            graph.AddFilter(grabFilter, "Grabber");
            graph.AddFilter(nullRenderer, "Null");
            Guid catCap = new Guid("FB6C4281-0353-11D1-905F-0000C0CC16BA");
            Guid catPrev = new Guid("FB6C4282-0353-11D1-905F-0000C0CC16BA");
            Guid medVid = new Guid("73646976-0000-0010-8000-00AA00389B71");
            GCHandle hCap = GCHandle.Alloc(catCap, GCHandleType.Pinned);
            GCHandle hPrev = GCHandle.Alloc(catPrev, GCHandleType.Pinned);
            GCHandle hVid = GCHandle.Alloc(medVid, GCHandleType.Pinned);
            int hr;
            try {
                hr = capGraph.RenderStream(hCap.AddrOfPinnedObject(), hVid.AddrOfPinnedObject(), capFilter, grabFilter, nullRenderer);
                if (hr < 0) hr = capGraph.RenderStream(hPrev.AddrOfPinnedObject(), hVid.AddrOfPinnedObject(), capFilter, grabFilter, nullRenderer);
                if (hr < 0) hr = capGraph.RenderStream(IntPtr.Zero, hVid.AddrOfPinnedObject(), capFilter, grabFilter, nullRenderer);
            } finally {
                hCap.Free(); hPrev.Free(); hVid.Free();
            }
            if (hr < 0) return 3;
            AMMediaType connMt = new AMMediaType();
            grabber.GetConnectedMediaType(connMt);
            if (connMt.formatPtr == IntPtr.Zero) return 3;
            VideoInfoHeader vih = (VideoInfoHeader)Marshal.PtrToStructure(connMt.formatPtr, typeof(VideoInfoHeader));
            Marshal.FreeCoTaskMem(connMt.formatPtr);
            int w = vih.bmiHeader.width;
            int rawH = vih.bmiHeader.height;
            int h = Math.Abs(rawH);
            if (w <= 0 || h <= 0) return 3;
            int stride = ((w * 3) + 3) & ~3;
            mc = (IMediaControl)graph;
            if (mc.Run() < 0) return 3;
            Stream stdout = Console.OpenStandardOutput();
            int allocSize = 0;
            while (true) {
                int size = 0;
                if (grabber.GetCurrentBuffer(ref size, IntPtr.Zero) == 0 && size >= stride * h) {
                    if (size > allocSize) {
                        if (bufPtr != IntPtr.Zero) Marshal.FreeHGlobal(bufPtr);
                        bufPtr = Marshal.AllocHGlobal(size);
                        allocSize = size;
                    }
                    if (grabber.GetCurrentBuffer(ref size, bufPtr) == 0) {
                        using (Bitmap bmp = new Bitmap(w, h, stride, PixelFormat.Format24bppRgb, bufPtr)) {
                            if (rawH > 0) bmp.RotateFlip(RotateFlipType.RotateNoneFlipY);
                            using (MemoryStream ms = new MemoryStream()) {
                                bmp.Save(ms, ImageFormat.Jpeg);
                                byte[] jpg = ms.ToArray();
                                byte[] hdr = new byte[8];
                                hdr[0] = 0x52; hdr[1] = 0x50; hdr[2] = 0x4A; hdr[3] = 0x47;
                                hdr[4] = (byte)((jpg.Length >> 24) & 0xFF);
                                hdr[5] = (byte)((jpg.Length >> 16) & 0xFF);
                                hdr[6] = (byte)((jpg.Length >> 8) & 0xFF);
                                hdr[7] = (byte)(jpg.Length & 0xFF);
                                stdout.Write(hdr, 0, 8);
                                stdout.Write(jpg, 0, jpg.Length);
                                stdout.Flush();
                            }
                        }
                    }
                }
                Thread.Sleep(55);
            }
        } catch (IOException) {
            return 0;
        } catch {
            return 3;
        } finally {
            if (mc != null) { try { mc.Stop(); } catch { } }
            if (bufPtr != IntPtr.Zero) Marshal.FreeHGlobal(bufPtr);
        }
    }
}
'@
Add-Type -ReferencedAssemblies System.Drawing -TypeDefinition $code
exit ([RockPizzaCam]::Run())