import React from 'react';
import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom';
import { Layout } from './components/Layout';
import { ProtectedRoute } from './components/ProtectedRoute';
import { AuthProvider } from './context/AuthContext';
import { AchievementsPage } from './pages/AchievementsPage';
import { CollectionEditorPage } from './pages/CollectionEditorPage';
import { CollectionsPage } from './pages/CollectionsPage';
import { DashboardPage } from './pages/DashboardPage';
import { LoginPage } from './pages/LoginPage';
import { PoiEditorPage } from './pages/PoiEditorPage';
import { PoisPage } from './pages/PoisPage';
import { TagsPage } from './pages/TagsPage';

export const AppRoutes: React.FC = () => {
  return (
    <Routes>
      <Route path="/login" element={<LoginPage />} />
      <Route element={<ProtectedRoute />}>
        <Route element={<Layout />}>
          <Route path="/" element={<DashboardPage />} />
          <Route path="/pois" element={<PoisPage />} />
          <Route path="/pois/new" element={<PoiEditorPage />} />
          <Route path="/pois/:id" element={<PoiEditorPage />} />
          <Route path="/collections" element={<CollectionsPage />} />
          <Route path="/collections/new" element={<CollectionEditorPage />} />
          <Route path="/collections/:id" element={<CollectionEditorPage />} />
          <Route path="/tags" element={<TagsPage />} />
          <Route path="/achievements" element={<AchievementsPage />} />
        </Route>
      </Route>
      <Route path="*" element={<Navigate to="/" replace />} />
    </Routes>
  );
};

export const App: React.FC = () => {
  return (
    <AuthProvider>
      <BrowserRouter>
        <AppRoutes />
      </BrowserRouter>
    </AuthProvider>
  );
};

export default App;
