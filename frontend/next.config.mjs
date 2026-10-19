/** @type {import('next').NextConfig} */
const backendUrl = process.env.EPAY_BACKEND_URL || "http://localhost:8090";
const nextConfig = {
  reactStrictMode: true,
  async rewrites() {
    return [
      {
        source: "/api/backend/:path*",
        destination: `${backendUrl}/:path*`,
      },
    ];
  },
};
export default nextConfig;
