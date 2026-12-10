using System;
using System.IO;
using System.Runtime.InteropServices.WindowsRuntime;
using System.Threading.Tasks;
using Windows.Graphics.Imaging;
using Windows.Storage.Streams;
using Windows.UI.Xaml.Media.Imaging;

namespace Ncrust.Player
{
    /// <summary>
    /// 全屏背景用的「封面抽象图」：把封面解码到 <see cref="Size"/>²，再做三次分离式盒式模糊
    /// （叠加后接近一次大半径高斯），得到一张已经没有可辨认结构的色场。
    ///
    /// 为什么不直接用 <c>BitmapImage.DecodePixelWidth</c> 缩小再放大：那只是把像素放大成几十个点宽的
    /// 方块，边界还是硬的 —— 看到的是「像素化」，不是「模糊」（实测：64px 解码铺到 1080 高，
    /// 满屏方块，负责人一眼看出来）。先在代码里把像素糊开，剩下的放大就只是在平滑渐变上插值。
    ///
    /// 为什么不用 XAML 的 AcrylicBrush：`BackgroundSource="Backdrop"` 在本机实测退化成不透明回退色
    /// （见 windows/AGENTS.md「已知的坑」）。为什么不引 Win2D：只为一次静态模糊加一个原生依赖不值得，
    /// 96²×25 采样的三次盒式模糊在这个尺寸上是毫秒级。
    /// </summary>
    internal static class CoverBlur
    {
        internal const int Size = 96;

        /// <summary>盒式模糊半径（96px 图上 12，相当于把整张图糊成 1/8 的分辨率）。</summary>
        private const int Radius = 12;

        private const int Passes = 3;

        /// <summary>解码 → 模糊 → WriteableBitmap。必须在 UI 线程调用（WriteableBitmap 是 UI 对象）。</summary>
        internal static async Task<WriteableBitmap> CreateAsync(Uri uri)
        {
            using (var stream = await RandomAccessStreamReference.CreateFromUri(uri).OpenReadAsync())
            {
                var decoder = await BitmapDecoder.CreateAsync(stream);
                var transform = new BitmapTransform
                {
                    ScaledWidth = Size,
                    ScaledHeight = Size,
                    InterpolationMode = BitmapInterpolationMode.Linear,
                };

                var data = await decoder.GetPixelDataAsync(
                    BitmapPixelFormat.Bgra8,
                    BitmapAlphaMode.Premultiplied,
                    transform,
                    ExifOrientationMode.IgnoreExifOrientation,
                    ColorManagementMode.DoNotColorManage);
                var pixels = data.DetachPixelData();

                // 像素循环放到线程池：96² 很小，但没必要占 UI 线程。
                var blurred = await Task.Run(() => Blur(pixels));

                var target = new WriteableBitmap(Size, Size);
                using (var targetStream = target.PixelBuffer.AsStream())
                {
                    targetStream.Write(blurred, 0, blurred.Length);
                }

                target.Invalidate();
                return target;
            }
        }

        private static byte[] Blur(byte[] source)
        {
            var current = source;
            for (var pass = 0; pass < Passes; pass++)
            {
                current = BoxPass(current, horizontal: true);
                current = BoxPass(current, horizontal: false);
            }

            return current;
        }

        private static byte[] BoxPass(byte[] source, bool horizontal)
        {
            var result = new byte[source.Length];
            for (var y = 0; y < Size; y++)
            {
                for (var x = 0; x < Size; x++)
                {
                    int b = 0, g = 0, r = 0, a = 0, count = 0;
                    for (var k = -Radius; k <= Radius; k++)
                    {
                        var sx = horizontal ? x + k : x;
                        var sy = horizontal ? y : y + k;
                        if (sx < 0 || sy < 0 || sx >= Size || sy >= Size)
                        {
                            continue;
                        }

                        var i = (sy * Size + sx) * 4;
                        b += source[i];
                        g += source[i + 1];
                        r += source[i + 2];
                        a += source[i + 3];
                        count++;
                    }

                    var o = (y * Size + x) * 4;
                    result[o] = (byte)(b / count);
                    result[o + 1] = (byte)(g / count);
                    result[o + 2] = (byte)(r / count);
                    result[o + 3] = (byte)(a / count);
                }
            }

            return result;
        }
    }
}
