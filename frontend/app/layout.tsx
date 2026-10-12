import "./globals.css";
import type { ReactNode } from "react";

export const metadata = {
  title: "e-Pay | Digital Payments",
  description: "e-Pay sandbox customer wallet"
};

export default function RootLayout({children}:{children:ReactNode}) {
  return <html lang="en"><body>{children}</body></html>;
}
