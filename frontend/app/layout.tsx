import "./globals.css";

export const metadata = {
  title: "e-Pay | Digital Payments",
  description: "e-Pay sandbox customer wallet"
};

export default function RootLayout({children}:{children:React.ReactNode}) {
  return <html lang="en"><body>{children}</body></html>;
}
