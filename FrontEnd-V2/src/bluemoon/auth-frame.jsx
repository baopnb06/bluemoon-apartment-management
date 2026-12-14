import { Building2, Moon } from 'lucide-react';
import { BlueMoonLogo } from './brand';

export default function AuthFrame({ children }) {
  return <main className="bm-auth">
    <section className="bm-auth-form">
      <div className="bm-auth-inner">
        <div className="mb-10"><BlueMoonLogo /></div>
        {children}
      </div>
    </section>
    <aside className="bm-auth-art" aria-label="BlueMoon Apartment">
      <div className="bm-auth-blueprint" aria-hidden="true"><Moon /><Building2 /></div>
      <div className="relative z-10 max-w-md">
        <p className="mb-3 text-sm font-semibold tracking-widest text-blue-200">BLUEMOON APARTMENT</p>
        <p className="text-3xl leading-tight font-semibold tracking-tight xl:text-4xl">Quản lý chung cư và dịch vụ cư dân</p>
      </div>
    </aside>
  </main>;
}
