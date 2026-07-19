import React, { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { useAuth } from '@/contexts/AuthContext';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { adminService, User } from '@/services/adminService';
import { settingsService, SystemSettings } from '@/services/settingsService';
import LanguageSwitch from '@/components/LanguageSwitch';
import {
    Shield,
    ArrowLeft,
    Users,
    UserPlus,
    Trash2,
    Loader2,
    Settings,
    Store,
    Receipt,
    MessageSquare,
    Save,
    Banana
} from 'lucide-react';
import { toast } from 'sonner';
import {
  AlertDialog, AlertDialogAction, AlertDialogCancel, AlertDialogContent,
  AlertDialogDescription, AlertDialogFooter, AlertDialogHeader, AlertDialogTitle,
} from '@/components/ui/alert-dialog';

const AdminPanel: React.FC = () => {
    const { user: currentUser } = useAuth();
    const [users, setUsers] = useState<User[]>([]);
    const [settings, setSettings] = useState<SystemSettings | null>(null);
    const [loading, setLoading] = useState(true);
    const [actionLoading, setActionLoading] = useState<string | null>(null);
    const [activeTab, setActiveTab] = useState<'users' | 'settings'>('users');
    const [deleteConfirm, setDeleteConfirm] = useState<{ open: boolean; id: string | null }>({ open: false, id: null });

    // Form state
    const [showAddForm, setShowAddForm] = useState(false);
    const [formData, setFormData] = useState({
        name: '',
        mobileNumber: '',
        password: ''
    });

    useEffect(() => {
        fetchData();
    }, []);

    const fetchData = async () => {
        try {
            setLoading(true);
            const [usersData, settingsData] = await Promise.all([
                adminService.getUsers(),
                settingsService.getSettings()
            ]);
            setUsers(usersData);
            setSettings(settingsData);
        } catch (error) {
            toast.error('Failed to fetch admin data');
        } finally {
            setLoading(false);
        }
    };

    const fetchUsers = async () => {
        try {
            const data = await adminService.getUsers();
            setUsers(data);
        } catch (error) {
            toast.error('Failed to fetch users');
        }
    };

    const handleCreateUser = async (e: React.FormEvent) => {
        e.preventDefault();
        try {
            setActionLoading('creating');
            await adminService.createUser(formData);
            toast.success('User created successfully', { duration: 2000 });
            setFormData({ name: '', mobileNumber: '', password: '' });
            setShowAddForm(false);
            fetchUsers();
        } catch (error: unknown) {
            const message = error instanceof Error ? error.message : 'Failed to create user';
            const axiosMsg = (error as { response?: { data?: { message?: string } } })?.response?.data?.message;
            toast.error(axiosMsg || message);
        } finally {
            setActionLoading(null);
        }
    };

    const handleToggleAdmin = async (user: User) => {
        const roles = user.roles ?? [];
        const isCurrentlyAdmin = roles.includes('ADMIN');
        const newRoles = isCurrentlyAdmin
            ? roles.filter(r => r !== 'ADMIN')
            : [...roles, 'ADMIN'];

        try {
            setActionLoading(user.id);
            await adminService.updateUserRoles(user.id, newRoles);
            toast.success(`Role updated for ${user.name}`, { duration: 2000 });
            fetchUsers();
        } catch (error) {
            toast.error('Failed to update roles');
        } finally {
            setActionLoading(null);
        }
    };

    const handleDeleteUser = async (userId: string) => {
        try {
            setActionLoading(userId);
            await adminService.deleteUser(userId);
            toast.success('User deleted successfully', { duration: 2000 });
            fetchUsers();
        } catch (error) {
            toast.error('Failed to delete user');
        } finally {
            setActionLoading(null);
            setDeleteConfirm({ open: false, id: null });
        }
    };

    const handleUpdateSettings = async (e: React.FormEvent) => {
        e.preventDefault();
        if (!settings) return;
        try {
            setActionLoading('settings');
            await settingsService.updateSettings(settings);
            toast.success('Settings updated successfully', { duration: 2000 });
        } catch (error) {
            toast.error('Failed to update settings');
        } finally {
            setActionLoading(null);
        }
    };

    return (
        <div className="min-h-screen bg-gradient-to-br from-background via-muted/20 to-background flex flex-col">
            {/* Header - matches Secondary Page Pattern */}
            <header className="header-bar">
                <div className="max-w-4xl mx-auto px-4 py-4 flex justify-between items-center">
                    <div className="flex items-center gap-3">
                        <Link to="/dashboard">
                            <Button variant="ghost" size="icon" className="hover:bg-muted">
                                <ArrowLeft className="w-10 h-10 text-gray-800" />
                            </Button>
                        </Link>
                        <div className="flex items-center gap-3">
                            <div className="logo-container w-10 h-10">
                                <Banana className="w-5 h-5 text-primary-foreground" />
                            </div>
                            <span className="text-xl font-bold text-foreground">Admin Console</span>
                        </div>
                    </div>
                    <LanguageSwitch />
                </div>
            </header>

            <main className="flex-1 max-w-4xl mx-auto px-4 py-8 w-full">
                {/* Welcome Section - matches Dashboard */}
                <div className="mb-8 animate-fade-in">
                    <h1 className="text-3xl font-bold text-foreground">
                        Admin <span className="text-primary">Console</span> 🛡️
                    </h1>
                    <p className="text-muted-foreground mt-2">Manage users and system settings</p>
                </div>

                {/* Tab Selector - uses stat-card pattern like Dashboard */}
                <div className="grid grid-cols-1 md:grid-cols-2 gap-6 mb-8">
                    <div
                        onClick={() => { setActiveTab('users'); setShowAddForm(false); }}
                        className={`stat-card animate-slide-up cursor-pointer ${activeTab === 'users' ? 'ring-2 ring-primary border-primary' : ''}`}
                       
                    >
                        <div className="flex items-center gap-5">
                            <div className="w-16 h-16 rounded-2xl bg-gradient-to-br from-primary/20 to-primary/5 flex items-center justify-center border border-primary/20">
                                <Users className="w-8 h-8 text-primary" />
                            </div>
                            <div>
                                <p className="text-lg font-bold text-foreground">User Management</p>
                                <p className="text-sm text-muted-foreground mt-1">View and manage system users</p>
                            </div>
                        </div>
                    </div>

                    <div
                        onClick={() => { setActiveTab('settings'); setShowAddForm(false); }}
                        className={`stat-card animate-slide-up cursor-pointer ${activeTab === 'settings' ? 'ring-2 ring-primary border-primary' : ''}`}
                       
                    >
                        <div className="flex items-center gap-5">
                            <div className="w-16 h-16 rounded-2xl bg-gradient-to-br from-accent/20 to-accent/5 flex items-center justify-center border border-accent/20">
                                <Settings className="w-8 h-8 text-accent" />
                            </div>
                            <div>
                                <p className="text-lg font-bold text-foreground">System Settings</p>
                                <p className="text-sm text-muted-foreground mt-1">Configure global parameters</p>
                            </div>
                        </div>
                    </div>
                </div>

                {/* Section Header */}
                <div className="flex justify-between items-center mb-6 animate-fade-in">
                    <h2 className="text-2xl font-bold text-foreground flex items-center gap-3">
                        {activeTab === 'users' ? <Users className="w-6 h-6 text-primary" /> : <Settings className="w-6 h-6 text-primary" />}
                        {activeTab === 'users' ? 'User Management' : 'System Settings'}
                    </h2>
                    {activeTab === 'users' && (
                        <Button
                            className="btn-primary gap-2"
                            onClick={() => setShowAddForm(!showAddForm)}
                        >
                            <UserPlus className="w-4 h-4" />
                            Add User
                        </Button>
                    )}
                </div>

                {activeTab === 'users' ? (
                    <>
                        {showAddForm && (
                            <div className="form-section animate-scale-in mb-8">
                                <div className="flex items-center gap-3 mb-6">
                                    <div className="w-10 h-10 rounded-xl bg-gradient-to-br from-primary/20 to-primary/5 flex items-center justify-center border border-primary/20">
                                        <UserPlus className="w-5 h-5 text-primary" />
                                    </div>
                                    <h2 className="text-xl font-bold text-foreground">Add New System User</h2>
                                </div>
                                <form onSubmit={handleCreateUser} className="grid grid-cols-1 md:grid-cols-3 gap-4">
                                    <div>
                                        <label className="form-label text-xs uppercase tracking-wider text-muted-foreground font-bold">Full Name</label>
                                        <Input
                                            type="text"
                                            required
                                            className="input-field w-full"
                                            placeholder="e.g. Rahul Patil"
                                            value={formData.name}
                                            onChange={e => setFormData({ ...formData, name: e.target.value })}
                                        />
                                    </div>
                                    <div>
                                        <label className="form-label text-xs uppercase tracking-wider text-muted-foreground font-bold">Mobile Number</label>
                                        <Input
                                            type="tel"
                                            required
                                            pattern="[0-9]{10}"
                                            className="input-field w-full"
                                            placeholder="10-digit mobile"
                                            value={formData.mobileNumber}
                                            onChange={e => setFormData({ ...formData, mobileNumber: e.target.value })}
                                        />
                                    </div>
                                    <div>
                                        <label className="form-label text-xs uppercase tracking-wider text-muted-foreground font-bold">Initial Password</label>
                                        <Input
                                            type="password"
                                            required
                                            className="input-field w-full"
                                            placeholder="••••••••"
                                            value={formData.password}
                                            onChange={e => setFormData({ ...formData, password: e.target.value })}
                                        />
                                    </div>
                                    <div className="md:col-span-3 flex justify-end gap-3 mt-4">
                                        <Button type="button" variant="outline" className="rounded-xl border-2 hover:border-primary/50 transition-colors" onClick={() => setShowAddForm(false)}>Cancel</Button>
                                        <Button type="submit" className="btn-primary min-w-[150px]" disabled={actionLoading === 'creating'}>
                                            {actionLoading === 'creating' ? <Loader2 className="w-4 h-4 animate-spin" /> : 'Create User'}
                                        </Button>
                                    </div>
                                </form>
                            </div>
                        )}

                        <div className="form-section animate-slide-up overflow-hidden">
                            <div className="flex items-center justify-between p-6 border-b border-border/50 bg-muted/30 -m-6 mb-0 px-6">
                                <div className="flex items-center gap-3">
                                    <Users className="w-5 h-5 text-primary" />
                                    <h2 className="text-lg font-bold text-foreground">System Users</h2>
                                </div>
                                <span className="text-xs font-bold text-muted-foreground bg-muted px-3 py-1 rounded-full border border-border">
                                    {users.length} TOTAL
                                </span>
                            </div>

                            <div className="desktop-table-container overflow-x-auto -mx-6">
                                <table className="w-full text-left">
                                    <thead className="bg-muted/20 text-xs font-bold uppercase tracking-wider text-muted-foreground border-b border-border/50">
                                        <tr>
                                            <th className="px-6 py-4">Name</th>
                                            <th className="px-6 py-4">Mobile</th>
                                            <th className="px-6 py-4">Roles</th>
                                            <th className="px-6 py-4 text-right">Actions</th>
                                        </tr>
                                    </thead>
                                    <tbody className="divide-y divide-border/50">
                                        {loading ? (
                                            <tr>
                                                <td colSpan={4} className="px-6 py-20 text-center">
                                                    <Loader2 className="w-10 h-10 animate-spin text-primary mx-auto mb-2" />
                                                    <p className="text-muted-foreground">Loading users...</p>
                                                </td>
                                            </tr>
                                        ) : users.length === 0 ? (
                                            <tr>
                                                <td colSpan={4} className="px-6 py-20 text-center text-muted-foreground">
                                                    No users found in the system.
                                                </td>
                                            </tr>
                                        ) : (
                                            users.map((u) => (
                                                <tr key={u.id} className="hover:bg-muted/30 transition-colors group">
                                                    <td className="px-6 py-4 font-medium">{u.name} {u.id === currentUser?.id && <span className="ml-2 text-[10px] bg-accent/10 text-accent px-2 py-0.5 rounded-full border border-accent/20 uppercase font-bold">You</span>}</td>
                                                    <td className="px-6 py-4 text-muted-foreground font-mono">{u.mobileNumber}</td>
                                                    <td className="px-6 py-4">
                                                        <div className="flex flex-wrap gap-2">
                                                            {(u.roles ?? []).map(role => (
                                                                <span key={role} className={`text-[10px] font-bold px-2 py-0.5 rounded-full border uppercase ${role === 'ADMIN' ? 'bg-primary/10 text-primary border-primary/20' : 'bg-muted text-muted-foreground border-border'}`}>
                                                                    {role}
                                                                </span>
                                                            ))}
                                                        </div>
                                                    </td>
                                                    <td className="px-6 py-4 text-right">
                                                        <div className="flex justify-end gap-2 transition-opacity">
                                                            <Button
                                                                variant="outline"
                                                                size="sm"
                                                                title={(u.roles ?? []).includes('ADMIN') ? 'Remove Admin' : 'Make Admin'}
                                                                className={`h-8 gap-2 text-xs font-semibold rounded-lg border-2 transition-colors ${(u.roles ?? []).includes('ADMIN') ? 'border-primary/30 bg-primary/5 text-primary hover:bg-primary/10 hover:text-primary' : 'border-accent/30 bg-accent/5 text-accent hover:bg-accent/10 hover:text-accent'}`}
                                                                onClick={() => handleToggleAdmin(u)}
                                                                disabled={actionLoading === u.id || u.id === currentUser?.id}
                                                            >
                                                                {actionLoading === u.id ? <Loader2 className="w-3 h-3 animate-spin" /> : <Shield className="w-3 h-3" />}
                                                                Role
                                                            </Button>
                                                            <Button
                                                                variant="ghost"
                                                                size="sm"
                                                                title="Delete User"
                                                                className="text-destructive hover:text-destructive hover:bg-destructive/10 rounded-lg"
                                                                onClick={() => setDeleteConfirm({ open: true, id: u.id })}
                                                                disabled={actionLoading === u.id || u.id === currentUser?.id}
                                                            >
                                                                {actionLoading === u.id ? <Loader2 className="w-3 h-3 animate-spin" /> : <Trash2 className="w-4 h-4" />}
                                                            </Button>
                                                        </div>
                                                    </td>
                                                </tr>
                                            ))
                                        )}
                                    </tbody>
                                </table>
                            </div>

                            {/* Mobile Card View */}
                            <div className="mobile-card-container px-4 pb-6 mt-4">
                                {!loading && users.length > 0 && users.map((u) => (
                                    <div key={u.id} className="stack-card">
                                        <div className="flex justify-between items-start mb-4">
                                            <div>
                                                <p className="font-bold text-lg">{u.name}</p>
                                                <p className="text-sm font-mono text-muted-foreground">{u.mobileNumber}</p>
                                            </div>
                                            {u.id === currentUser?.id && (
                                                <span className="text-[10px] bg-accent/10 text-accent px-2 py-0.5 rounded-full border border-accent/20 uppercase font-bold">You</span>
                                            )}
                                        </div>
                                        <div className="stack-card-row">
                                            <span className="stack-card-label">Roles</span>
                                            <div className="flex flex-wrap gap-2 justify-end">
                                                {(u.roles ?? []).map(role => (
                                                    <span key={role} className={`text-[10px] font-bold px-2 py-0.5 rounded-full border uppercase ${role === 'ADMIN' ? 'bg-primary/10 text-primary border-primary/20' : 'bg-muted text-muted-foreground border-border'}`}>
                                                        {role}
                                                    </span>
                                                ))}
                                            </div>
                                        </div>
                                        <div className="flex gap-2 mt-4 pt-4 border-t border-border/30">
                                            <Button
                                                variant="outline"
                                                size="sm"
                                                className={`flex-1 h-10 gap-2 text-xs font-bold rounded-xl border-2 transition-colors ${(u.roles ?? []).includes('ADMIN') ? 'border-primary/30 bg-primary/5 text-primary' : 'border-accent/30 bg-accent/5 text-accent'}`}
                                                onClick={() => handleToggleAdmin(u)}
                                                disabled={actionLoading === u.id || u.id === currentUser?.id}
                                            >
                                                {actionLoading === u.id ? <Loader2 className="w-3 h-3 animate-spin" /> : <Shield className="w-3 h-3" />}
                                                ROLE
                                            </Button>
                                            <Button
                                                variant="outline"
                                                size="sm"
                                                className="w-12 h-10 text-destructive border-destructive/20 border-2 rounded-xl"
                                                onClick={() => setDeleteConfirm({ open: true, id: u.id })}
                                                disabled={actionLoading === u.id || u.id === currentUser?.id}
                                            >
                                                <Trash2 className="w-4 h-4" />
                                            </Button>
                                        </div>
                                    </div>
                                ))}
                                {loading && (
                                    <div className="text-center py-10">
                                        <Loader2 className="w-10 h-10 animate-spin text-primary mx-auto mb-2" />
                                        <p className="text-muted-foreground">Loading users...</p>
                                    </div>
                                )}
                            </div>
                        </div>
                    </>
                ) : (
                    <div className="animate-slide-up grid grid-cols-1 lg:grid-cols-3 gap-8">
                        <div className="lg:col-span-2 flex flex-col gap-6">
                            {/* Shop Identity */}
                            <div className="form-section">
                                <div className="flex items-center gap-3 mb-6">
                                    <div className="w-10 h-10 rounded-xl bg-gradient-to-br from-primary/20 to-primary/5 flex items-center justify-center border border-primary/20">
                                        <Store className="w-5 h-5 text-primary" />
                                    </div>
                                    <h3 className="font-bold text-foreground text-lg">Shop Identity</h3>
                                </div>
                                <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
                                    <div className="md:col-span-2">
                                        <label className="form-label text-xs uppercase font-bold text-muted-foreground">Shop Name</label>
                                        <input
                                            type="text"
                                            className="input-field w-full"
                                            value={settings?.shopName || ''}
                                            onChange={e => setSettings(s => s ? { ...s, shopName: e.target.value } : null)}
                                        />
                                    </div>
                                    <div>
                                        <label className="form-label text-xs uppercase font-bold text-muted-foreground">Mobile Number</label>
                                        <input
                                            type="text"
                                            className="input-field w-full font-mono"
                                            value={settings?.shopMobile || ''}
                                            onChange={e => setSettings(s => s ? { ...s, shopMobile: e.target.value } : null)}
                                        />
                                    </div>
                                    <div className="md:col-span-2">
                                        <label className="form-label text-xs uppercase font-bold text-muted-foreground">Shop Address</label>
                                        <textarea
                                            className="input-field w-full min-h-[80px]"
                                            value={settings?.shopAddress || ''}
                                            onChange={e => setSettings(s => s ? { ...s, shopAddress: e.target.value } : null)}
                                        />
                                    </div>
                                </div>
                            </div>

                            {/* Bill Defaults */}
                            <div className="form-section">
                                <div className="flex items-center gap-3 mb-6">
                                    <div className="w-10 h-10 rounded-xl bg-gradient-to-br from-accent/20 to-accent/5 flex items-center justify-center border border-accent/20">
                                        <Receipt className="w-5 h-5 text-accent" />
                                    </div>
                                    <h3 className="font-bold text-foreground text-lg">Bill Defaults</h3>
                                </div>
                                <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
                                    <div>
                                        <label className="form-label text-xs uppercase font-bold text-muted-foreground">Danda %</label>
                                        <input
                                            type="number"
                                            step="0.01"
                                            className="input-field w-full font-mono"
                                            value={settings?.dandaPercentage ? Math.round(settings.dandaPercentage * 10000) / 100 : ''}
                                            onChange={e => setSettings(s => s ? { ...s, dandaPercentage: (parseFloat(e.target.value) / 100) || 0 } : null)}
                                        />
                                    </div>
                                    <div>
                                        <label className="form-label text-xs uppercase font-bold text-muted-foreground">Box Weight (kg)</label>
                                        <input
                                            type="number"
                                            step="0.1"
                                            className="input-field w-full font-mono"
                                            value={settings?.boxWeightKg ?? ''}
                                            onChange={e => setSettings(s => s ? { ...s, boxWeightKg: parseFloat(e.target.value) || 0 } : null)}
                                        />
                                    </div>
                                    <div>
                                        <label className="form-label text-xs uppercase font-bold text-muted-foreground">Bill ID Prefix</label>
                                        <input
                                            type="text"
                                            className="input-field w-full font-mono uppercase"
                                            value={settings?.billPrefix || ''}
                                            onChange={e => setSettings(s => s ? { ...s, billPrefix: e.target.value } : null)}
                                        />
                                    </div>
                                </div>
                            </div>
                        </div>

                        <div className="flex flex-col gap-6">
                            {/* WhatsApp Template */}
                            <div className="form-section flex-1">
                                <div className="flex items-center gap-3 mb-6">
                                    <div className="w-10 h-10 rounded-xl bg-gradient-to-br from-accent/20 to-accent/5 flex items-center justify-center border border-accent/20">
                                        <MessageSquare className="w-5 h-5 text-accent" />
                                    </div>
                                    <h3 className="font-bold text-foreground text-lg">WhatsApp Template</h3>
                                </div>
                                <div>
                                    <label className="form-label text-xs uppercase font-bold text-muted-foreground">Message Body</label>
                                    <textarea
                                        className="input-field w-full min-h-[150px] text-sm"
                                        placeholder="Use %s for dynamic values"
                                        value={settings?.whatsappTemplate || ''}
                                        onChange={e => setSettings(s => s ? { ...s, whatsappTemplate: e.target.value } : null)}
                                    />
                                    <p className="text-[10px] text-muted-foreground mt-2 italic">
                                        Note: %s will be replaced by Shop Name and Bill Amount.
                                    </p>
                                </div>
                            </div>

                            <Button
                                className="btn-accent w-full h-14 text-lg font-bold gap-2"
                                onClick={handleUpdateSettings}
                                disabled={actionLoading === 'settings'}
                            >
                                {actionLoading === 'settings' ? <Loader2 className="w-6 h-6 animate-spin" /> : <Save className="w-6 h-6" />}
                                SAVE SETTINGS
                            </Button>
                        </div>
                    </div>
                )}
            </main>

            {/* Delete Confirmation Dialog */}
            <AlertDialog open={deleteConfirm.open} onOpenChange={(open) => !open && setDeleteConfirm({ open: false, id: null })}>
              <AlertDialogContent>
                <AlertDialogHeader>
                  <AlertDialogTitle>Delete User</AlertDialogTitle>
                  <AlertDialogDescription>
                    Are you sure you want to delete this user? This action cannot be undone.
                  </AlertDialogDescription>
                </AlertDialogHeader>
                <AlertDialogFooter>
                  <AlertDialogCancel>Cancel</AlertDialogCancel>
                  <AlertDialogAction
                    className="bg-destructive text-destructive-foreground hover:bg-destructive/90"
                    onClick={() => deleteConfirm.id && handleDeleteUser(deleteConfirm.id)}
                  >
                    Delete
                  </AlertDialogAction>
                </AlertDialogFooter>
              </AlertDialogContent>
            </AlertDialog>
        </div>
    );
};

export default AdminPanel;
