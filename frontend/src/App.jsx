import { Navigate, Route, Routes } from "react-router-dom";
import Header from "./components/Header.jsx";
import AuthModal from "./components/AuthModal.jsx";
import PairingPage from "./pages/PairingPage.jsx";
import CocktailPage from "./pages/CocktailPage.jsx";
import BoardPage from "./pages/BoardPage.jsx";
import DutchPage from "./pages/DutchPage.jsx";
import AdminPage from "./pages/AdminPage.jsx";

export default function App() {
  return (
    <>
      <Header />
      <main className="wrap">
        <Routes>
          <Route path="/" element={<Navigate to="/pairing" replace />} />
          <Route path="/pairing" element={<PairingPage />} />
          <Route path="/cocktail" element={<CocktailPage />} />
          <Route path="/board" element={<BoardPage />} />
          <Route path="/dutch" element={<DutchPage />} />
          <Route path="/admin" element={<AdminPage />} />
          <Route path="*" element={<Navigate to="/pairing" replace />} />
        </Routes>
      </main>
      <footer className="wrap">추교현 · 장동우 백엔드 실습 프로젝트 · React + Spring Boot</footer>
      <AuthModal />
    </>
  );
}
